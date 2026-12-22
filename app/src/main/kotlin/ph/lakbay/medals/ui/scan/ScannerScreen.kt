package ph.lakbay.medals.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.QrParser
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.core.scan.ScanGeometry
import ph.lakbay.core.scan.ScanMessages
import ph.lakbay.core.scan.ScanSquare
import ph.lakbay.core.scan.ViewPoint
import ph.lakbay.medals.ui.theme.LightSystemBarIcons
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.roundToInt

private const val SNAP_MS = 220
private const val FLOOD_MS = 450
private const val FLIP_IN_MS = 600
private const val HOLD_AWARD_MS = 1_800L
private const val SPIN_MS = 900
private val DarkGreen = Color(0xFF0E3B26)

private sealed interface Phase {
    data object Idle : Phase

    data object Checking : Phase

    data class Refused(
        val reason: String,
    ) : Phase

    data class Awarded(
        val landmarkId: String,
        val colour: Color,
    ) : Phase
}

/**
 * The scanner (spec section 5). At rest: a clear square, everything else greyed, no text, no buttons; Back closes it.
 * Only a code whose centre is inside the square counts. [onClose] gets a short notice when it could not open.
 * [onAwarded] runs after a medal is won, so the caller can refresh its list.
 */
@Composable
fun ScannerScreen(
    api: LakbayApi,
    entries: List<MedalEntry>,
    onAwarded: () -> Unit,
    onClose: (notice: String?) -> Unit,
) {
    val context = LocalContext.current
    val currentEntries by rememberUpdatedState(entries)
    var granted by remember { mutableStateOf(hasPermissions(context)) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = hasPermissions(context)
            if (!granted) onClose("Camera and precise location are both needed to scan.")
        }
    LaunchedEffect(Unit) { if (!granted) ask.launch(PERMISSIONS) }
    BackHandler { onClose(null) }
    LightSystemBarIcons()
    if (!granted) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<Phase>(Phase.Idle) }
    var view by remember { mutableStateOf(0 to 0) }
    val density = LocalDensity.current.density

    val resting = if (view.first > 0) ScanSquare.centred(view.first.toFloat(), view.second.toFloat()) else null
    val left = remember { Animatable(0f) }
    val top = remember { Animatable(0f) }
    val size = remember { Animatable(0f) }
    val roundness = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val flood = remember { Animatable(0f) }
    val toGreen = remember { Animatable(0f) }
    val flip = remember { Animatable(90f) }
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(
        0f,
        (2 * PI).toFloat(),
        infiniteRepeatable(tween(SPIN_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )

    suspend fun settle() {
        val s = resting ?: return
        left.animateTo(s.left, tween(SNAP_MS))
        top.snapTo(s.top)
        size.snapTo(s.size)
    }
    LaunchedEffect(resting) {
        val s = resting ?: return@LaunchedEffect
        left.snapTo(s.left)
        top.snapTo(s.top)
        size.snapTo(s.size)
    }

    // Called on the main thread for each Lakbay-looking code found inside the square.
    fun onCode(
        raw: String,
        box: RectF,
    ) {
        if (phase != Phase.Idle) return
        phase = Phase.Checking
        scope.launch {
            // 1. Found: the square snaps onto the code.
            left.animateTo(box.left, tween(SNAP_MS))
            top.snapTo(box.top)
            size.snapTo(maxOf(box.width(), box.height()))
            // 2. Checking: it curls into a blank bone-white medal while the server decides.
            roundness.animateTo(1f, tween(SNAP_MS))
            val fix = readFix(context)
            val answer = withContext(Dispatchers.IO) { api.claimMedal(raw, fix) }
            val status = (answer as? ApiResult.Ok)?.value?.status
            if (status == ClaimStatus.AWARDED) {
                val id = (answer as ApiResult.Ok).value.landmarkId.orEmpty()
                val rgb = currentEntries.firstOrNull { it.id == id }?.landmark?.fieldColorRgb ?: 0x143F2B
                flip.snapTo(90f)
                flood.snapTo(0f)
                toGreen.snapTo(0f)
                phase = Phase.Awarded(id, Color(0xFF000000.toInt() or rgb))
                // 3. Accepted: flood with the field colour, then dark green, and the medal flips in.
                flood.animateTo(1f, tween(FLOOD_MS))
                toGreen.animateTo(1f, tween(FLOOD_MS))
                flip.animateTo(0f, tween(FLIP_IN_MS))
                delay(HOLD_AWARD_MS)
                onAwarded()
                onClose(null)
            } else {
                // 4. Refused: the blank medal shakes, the reason shows for 4 seconds, the square returns.
                val reason = status?.let(ScanMessages::reason) ?: ScanMessages.NO_CONNECTION
                phase = Phase.Refused(reason)
                for (dx in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) shake.animateTo(dx, tween(60))
                delay(ScanMessages.REASON_SECONDS * 1_000L)
                roundness.animateTo(0f, tween(SNAP_MS))
                settle()
                phase = Phase.Idle
            }
        }
    }

    val latest by rememberUpdatedState(::onCode)
    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { view = it.width to it.height }) {
        CameraFeed(view, resting) { raw, box -> latest(raw, box) }
        if (resting != null) {
            ScanWindow(
                left.value,
                top.value,
                size.value,
                roundness.value,
                if (phase == Phase.Checking) spin else 0f,
                Modifier.offset { IntOffset((shake.value * density).roundToInt(), 0) },
            )
        }
        (phase as? Phase.Refused)?.let { refused ->
            Text(
                refused.reason,
                Modifier.align(Alignment.BottomCenter).padding(32.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        (phase as? Phase.Awarded)?.let { won ->
            val colour =
                androidx.compose.ui.graphics
                    .lerp(won.colour, DarkGreen, toGreen.value)
            Box(Modifier.fillMaxSize().background(colour.copy(alpha = flood.value)))
            AwardedMedal(won.landmarkId, flip.value)
        }
    }
}

private val PERMISSIONS = arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION)

private fun hasPermissions(context: android.content.Context) =
    PERMISSIONS.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/** The camera picture plus the code reader. Reports a code only when its centre is inside the square. */
@Composable
private fun CameraFeed(
    view: Pair<Int, Int>,
    square: ScanSquare?,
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
                    if (found != null && vw > 0 && square != null && QrParser.looksLikeLakbay(found.text)) {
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
            provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, use, analysis)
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
