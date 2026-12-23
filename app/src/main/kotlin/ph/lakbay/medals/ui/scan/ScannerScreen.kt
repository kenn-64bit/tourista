package ph.lakbay.medals.ui.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.RectF
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.QrParser
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.gallery.LandmarkSearch
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.core.scan.ScanGeometry
import ph.lakbay.core.scan.ScanMessages
import ph.lakbay.core.scan.ScanSquare
import ph.lakbay.core.scan.ViewPoint
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LocalLeaving
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.components.sheetChange
import ph.lakbay.medals.ui.reveal.MedalRevealScreen
import ph.lakbay.medals.ui.reveal.RevealFacts
import ph.lakbay.medals.ui.theme.FixedColors
import ph.lakbay.medals.ui.theme.LightSystemBarIcons
import ph.lakbay.medals.ui.theme.Space
import java.time.ZoneId
import java.util.concurrent.Executors

private const val SNAP_MS = 220
private const val AFTER_CANCEL_MS = 2_000L

private sealed interface Phase {
    data object Idle : Phase

    data object Checking : Phase

    data class Refused(
        val icon: String,
        val title: String,
        val body: String?,
    ) : Phase

    /** The server said yes; the medal waits for the person to receive it. */
    data class Scanned(
        val facts: RevealFacts,
    ) : Phase

    data class Awarded(
        val facts: RevealFacts,
    ) : Phase
}

/** What a refused scan says (design section 8.3). Reasons without a picture use the same sheet. */
private fun refusal(status: ClaimStatus?): Phase.Refused =
    when (status) {
        null -> {
            Phase.Refused("offline", "No connection", "Check your signal, then scan again.")
        }

        ClaimStatus.INVALID -> {
            Phase.Refused(
                "error-circle",
                "This isn’t a Lakbay code",
                "Look for the marker with the Lakbay name, usually near the entrance.",
            )
        }

        ClaimStatus.TOO_FAR -> {
            Phase.Refused(
                "place",
                "You’re too far from this landmark",
                "Medals can only be collected on site. If you’re already there, step outside and scan again.",
            )
        }

        else -> {
            Phase.Refused("error-circle", "Couldn’t scan this QR", ScanMessages.reason(status))
        }
    }

/** The facts for the reveal, counting the new medal before the list has been fetched again. */
private fun revealFacts(
    entries: List<MedalEntry>,
    id: String,
    collector: String,
): RevealFacts? {
    val now = System.currentTimeMillis()
    val after =
        entries.map {
            if (it.id != id) it else it.copy(server = it.server.copy(earned = true, earnedAtMillis = now))
        }
    val entry = after.firstOrNull { it.id == id } ?: return null
    return RevealFacts(
        entry = entry,
        shapes = LandmarkSearch.caseOrder(after).map { it.landmark.shape },
        earned = after.count { it.earned },
        collector = collector,
        received = "Received ${LandmarkSearch.longDate(now, ZoneId.systemDefault())}",
    )
}

/**
 * The scanner (spec section 5, design section 8.3). At rest: a clear square, everything else greyed, no text, one
 * close button. Only a code whose centre is inside the square counts. [onChanged] runs when the list
 * should be fetched again. [onClose] may carry a short message, and [onRevealDone] ends a successful scan.
 */
@Composable
fun ScannerScreen(
    api: LakbayApi,
    entries: List<MedalEntry>,
    collector: String,
    onChanged: () -> Unit,
    onClose: (message: String?) -> Unit,
    onRevealDone: (landmarkId: String, viewCase: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val currentEntries by rememberUpdatedState(entries)
    var granted by remember { mutableStateOf(hasPermissions(context)) }
    var answered by rememberSaveable { mutableStateOf(false) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = hasPermissions(context)
            answered = true
        }
    LaunchedEffect(Unit) { if (!granted && !answered) ask.launch(PERMISSIONS) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasPermissions(context) }
    var phase by remember { mutableStateOf<Phase>(Phase.Idle) }
    // Leaving after a good scan must still tell the person the medal is theirs.
    val leave: () -> Unit = {
        val won = phase as? Phase.Scanned
        if (won != null) onRevealDone(won.facts.entry.id, false) else onClose(null)
    }
    // While the scanner slides away it must not act on Back or on what the camera still sees.
    val leaving by rememberUpdatedState(LocalLeaving.current)
    BackHandler(!leaving) { leave() }
    if (!granted) {
        if (answered) {
            MissingPermission(context) { onClose(null) }
        } else {
            LightSystemBarIcons()
            Box(Modifier.fillMaxSize().background(FixedColors.scanner))
        }
        return
    }

    val scope = rememberCoroutineScope()
    (phase as? Phase.Awarded)?.let { won ->
        val id = won.facts.entry.id
        MedalRevealScreen(won.facts, onClose = { onRevealDone(id, false) }, onViewCase = { onRevealDone(id, true) })
        return
    }
    LightSystemBarIcons()

    var view by remember { mutableStateOf(0 to 0) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var claim by remember { mutableStateOf<Job?>(null) }
    var quietUntil by remember { mutableLongStateOf(0L) }
    // The camera switches its light off when the screen is left, so the button must follow.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { torch = false }

    val resting = if (view.first > 0) ScanSquare.centred(view.first.toFloat(), view.second.toFloat()) else null
    val left = remember { Animatable(0f) }
    val top = remember { Animatable(0f) }
    val size = remember { Animatable(0f) }

    suspend fun settle() {
        val s = resting ?: return
        left.snapTo(s.left)
        top.snapTo(s.top)
        size.snapTo(s.size)
    }
    LaunchedEffect(resting) { settle() }

    fun again() {
        scope.launch {
            settle()
            phase = Phase.Idle
        }
    }

    fun cancel() {
        claim?.cancel()
        quietUntil = System.currentTimeMillis() + AFTER_CANCEL_MS
        again()
    }

    // Called on the main thread for each Lakbay-looking code found inside the square.
    fun onCode(
        raw: String,
        box: RectF,
    ) {
        if (leaving || phase != Phase.Idle || System.currentTimeMillis() < quietUntil) return
        // Another app's code is refused on the phone: there is nothing to ask the server.
        if (!QrParser.looksLikeLakbay(raw)) {
            phase = refusal(ClaimStatus.INVALID)
            return
        }
        phase = Phase.Checking
        claim =
            scope.launch {
                // The square snaps onto the code while the server decides.
                left.animateTo(box.left, tween(SNAP_MS))
                top.snapTo(box.top)
                size.snapTo(maxOf(box.width(), box.height()))
                val fix = readFix(context)
                // A claim that was sent is seen through even if the person cancels or leaves: the server may
                // award it, so the list is asked for again once it has answered.
                val answer =
                    withContext(NonCancellable) {
                        val result = withContext(Dispatchers.IO) { api.claimMedal(raw, fix) }
                        onChanged()
                        result
                    }
                ensureActive()
                val response = (answer as? ApiResult.Ok)?.value
                if (response?.status != ClaimStatus.AWARDED) {
                    phase = refusal(response?.status)
                    return@launch
                }
                val facts = revealFacts(currentEntries, response.landmarkId.orEmpty(), collector)
                if (facts == null) onClose("Medal added.") else phase = Phase.Scanned(facts)
            }
    }

    val latest by rememberUpdatedState(::onCode)
    TestCodes(resting) { raw, box -> latest(raw, box) }
    Box(Modifier.fillMaxSize().background(FixedColors.scanner).onSizeChanged { view = it.width to it.height }) {
        CameraFeed(view, resting, { camera = it }) { raw, box -> latest(raw, box) }
        if (resting != null) ScanWindow(left.value, top.value, size.value)

        val active = camera?.takeIf { it.cameraInfo.hasFlashUnit() }
        val onTorch =
            active?.let {
                {
                    torch = !torch
                    it.cameraControl.enableTorch(torch)
                    Unit
                }
            }
        if (phase == Phase.Idle) {
            IconAction(
                "close",
                "Close scanner",
                leave,
                Modifier.statusBarsPadding().padding(horizontal = Space.m, vertical = Space.xs),
                color = FixedColors.onScanner,
            )
        } else {
            val caption =
                when (phase) {
                    Phase.Checking -> "Code found"
                    is Phase.Refused -> "Failed to scan QR"
                    else -> "Code accepted"
                }
            ScanHeader(caption, torch, onTorch, leave)
        }
        val still = reducedMotion()
        AnimatedContent(
            targetState = phase,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            contentKey = { it::class },
            contentAlignment = Alignment.BottomCenter,
            transitionSpec = { sheetChange(still) },
            label = "scan sheet",
        ) { now ->
            when (now) {
                Phase.Checking -> {
                    ScanSheet(
                        icon = null,
                        title = "Checking your code",
                        body = "This can take up to 10 seconds on a weak signal. Keep Lakbay open.",
                        button = "Cancel",
                        onButton = ::cancel,
                        kind = ButtonKind.SECOND,
                    )
                }

                is Phase.Refused -> {
                    ScanSheet(
                        icon = now.icon,
                        title = now.title,
                        body = now.body,
                        button = "Scan again",
                        onButton = ::again,
                    )
                }

                is Phase.Scanned -> {
                    ScanSheet(
                        icon = "check",
                        title = "QR scanned successfully",
                        body = now.facts.entry.landmark.name,
                        button = "Receive medal",
                        onButton = { phase = Phase.Awarded(now.facts) },
                    )
                }

                // Nothing under the camera. A new medal replaces the whole scanner with the reveal.
                Phase.Idle, is Phase.Awarded -> {
                    Spacer(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Debug builds only: codes sent by the test tools go the same way as codes the camera reads. */
@Composable
private fun TestCodes(
    square: ScanSquare?,
    onCode: (String, RectF) -> Unit,
) {
    val app = LocalContext.current.applicationContext as LakbayApp
    val latest by rememberUpdatedState(onCode)
    LaunchedEffect(square) {
        if (square == null || app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return@LaunchedEffect
        app.testCodes.collect {
            latest(it, RectF(square.left, square.top, square.left + square.size, square.top + square.size))
        }
    }
}

/** Says which permission is missing and leads to the phone's settings. */
@Composable
private fun MissingPermission(
    context: Context,
    onClose: () -> Unit,
) {
    val camera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
    val noCamera = camera != PackageManager.PERMISSION_GRANTED
    ScanBlocked(
        title = if (noCamera) "Lakbay can’t use your camera" else "Lakbay can’t use your location",
        body =
            if (noCamera) {
                "Turn on Camera in your phone settings to scan markers. Precise location is needed too."
            } else {
                "Turn on precise location in your phone settings. Medals can only be collected on site."
            },
        onSettings = {
            val page = Uri.fromParts("package", context.packageName, null)
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, page))
        },
        onClose = onClose,
    )
}

private val PERMISSIONS = arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION)

private fun hasPermissions(context: android.content.Context) =
    PERMISSIONS.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/** The camera picture plus the code reader. Reports a code only when its centre is inside the square. */
@Composable
private fun CameraFeed(
    view: Pair<Int, Int>,
    square: ScanSquare?,
    onCamera: (Camera) -> Unit,
    onCode: (String, RectF) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val currentSquare by rememberUpdatedState(square)
    val currentView by rememberUpdatedState(view)
    val currentOnCode by rememberUpdatedState(onCode)
    val preview =
        remember {
            PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
        }
    DisposableEffect(lifecycle) {
        val executor = Executors.newSingleThreadExecutor()
        val reader = QRCodeReader()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val use = Preview.Builder().build().also { it.surfaceProvider = preview.surfaceProvider }
            val analysis =
                ImageAnalysis
                    .Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
            analysis.setAnalyzer(executor) { proxy ->
                try {
                    val found = decode(reader, proxy)
                    val (vw, vh) = currentView
                    val square = currentSquare
                    if (found != null && vw > 0 && square != null) {
                        val a = found.toView(found.left, found.top, vw, vh)
                        val b = found.toView(found.right, found.bottom, vw, vh)
                        val centre = ViewPoint((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                        // Only a code whose centre is inside the clear square counts.
                        if (square.contains(centre)) {
                            ContextCompat.getMainExecutor(context).execute {
                                currentOnCode(found.text, RectF(a.x, a.y, b.x, b.y))
                            }
                        }
                    }
                } finally {
                    proxy.close()
                }
            }
            provider.unbindAll()
            onCamera(provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, use, analysis))
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView({ preview }, Modifier.fillMaxSize())
}

/** A code read from one camera frame: its text and its box in the upright picture ([width] x [height]). */
private class Found(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
) {
    fun toView(
        x: Float,
        y: Float,
        viewWidth: Int,
        viewHeight: Int,
    ) = ScanGeometry.frameToView(x, y, width, height, viewWidth.toFloat(), viewHeight.toFloat())
}

private const val BOX_GROW = 1.3f

/** Reads a QR code from the brightness plane of a camera frame. Returns null when there is none. */
private fun decode(
    reader: QRCodeReader,
    proxy: ImageProxy,
): Found? {
    val plane = proxy.planes[0]
    val data = ByteArray(plane.buffer.remaining()).also { plane.buffer.get(it) }
    val source = PlanarYUVLuminanceSource(data, plane.rowStride, proxy.height, 0, 0, proxy.width, proxy.height, false)
    val result =
        try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.TRY_HARDER to true))
        } catch (_: ReaderException) {
            // Nothing readable in this frame: the next one will do.
            return null
        } finally {
            reader.reset()
        }
    val rotation = proxy.imageInfo.rotationDegrees
    val (shownW, shownH) = ScanGeometry.shownSize(proxy.width, proxy.height, rotation)
    val points =
        result.resultPoints.map {
            ScanGeometry.upright(it.x, it.y, proxy.width.toFloat(), proxy.height.toFloat(), rotation)
        }
    if (points.size < 3) return null
    // The finder-pattern centres sit 3.5 modules inside the corners, so their box is grown to cover the whole code.
    val cx = (points.minOf { it.x } + points.maxOf { it.x }) / 2f
    val cy = (points.minOf { it.y } + points.maxOf { it.y }) / 2f
    val half =
        maxOf(points.maxOf { it.x } - points.minOf { it.x }, points.maxOf { it.y } - points.minOf { it.y }) / 2f *
            BOX_GROW
    return Found(result.text, cx - half, cy - half, cx + half, cy + half, shownW.toFloat(), shownH.toFloat())
}
