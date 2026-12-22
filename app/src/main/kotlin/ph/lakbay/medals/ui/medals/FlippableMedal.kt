package ph.lakbay.medals.ui.medals

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import ph.lakbay.core.gallery.ShinePoint
import ph.lakbay.core.gallery.TiltTracker
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.theme.Motion

private const val HINT_AFTER_MS = 500L
private const val HINT_BACK_MS = 800L
private const val SENSOR_PERIOD_US = 16_000
private const val FRONT_GLOSS = 0.62f
private const val PICTURE_GLOSS = 0.55f
private const val BACK_GLOSS = 0.2f

/** The round picture inside the frame, as parts of the medal image's side. */
private const val PICTURE_DOWN = 0.497f
private const val PICTURE_RADIUS = 0.33f

/** Clear space around the image, so the layer that carries the gloss does not cut the rim off. */
private const val RIM_ROOM_DP = 5

private val GLOSS =
    listOf(0.39f to 0f, 0.44f to 0.25f, 0.49f to 1f, 0.51f to 0.9f, 0.55f to 0.25f) +
        listOf(0.58f to 0f, 0.6f to 0f, 0.62f to 0.4f, 0.64f to 0f)

/** The angle of the gloss, 112 degrees as CSS counts them, as a direction. */
private val ACROSS = Offset(0.927f, 0.375f)

/** The shine as it shows now: it follows the phone's tilt, or a dragging finger where there is no sensor. */
@Composable
private fun rememberShine(hint: Boolean): Pair<ShinePoint, Modifier> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = reducedMotion()
    var shown by remember { mutableStateOf(ShinePoint.REST) }
    val target = remember { arrayOf(ShinePoint.REST) }
    var hinting by remember { mutableStateOf(hint && !still) }
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_GRAVITY) }

    if (!still) {
        if (hint) {
            LaunchedEffect(Unit) {
                delay(HINT_AFTER_MS)
                target[0] = ShinePoint(1f, 0f)
                delay(HINT_BACK_MS)
                target[0] = ShinePoint.REST
                hinting = false
            }
        }
        LaunchedEffect(lifecycle) {
            // Only while the page is on screen.
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val tracker = TiltTracker()
                val listener =
                    object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            val next = tracker.target(event.values[0], event.values[1], event.values[2])
                            if (!hinting) target[0] = next
                        }

                        override fun onAccuracyChanged(
                            changed: Sensor,
                            accuracy: Int,
                        ) = Unit
                    }
                if (sensor != null) manager.registerListener(listener, sensor, SENSOR_PERIOD_US)
                try {
                    while (true) withFrameNanos { shown = shown.toward(target[0]) }
                } finally {
                    manager.unregisterListener(listener)
                }
            }
        }
    }

    val drag =
        if (still || sensor != null) {
            Modifier
        } else {
            Modifier.pointerInput(Unit) {
                detectDragGestures(onDragEnd = { target[0] = ShinePoint.REST }) { change, _ ->
                    target[0] =
                        ShinePoint(
                            (change.position.x / size.width * 2 - 1).coerceIn(-1f, 1f),
                            (change.position.y / size.height * 2 - 1).coerceIn(-1f, 1f),
                        )
                }
            }
        }
    return shown to drag
}

/** A diagonal white gloss three medals wide, placed [across] percent of the way, only where the medal is. */
private fun DrawScope.gloss(
    across: Float,
    strength: Float,
) {
    val wide = size.width * 3
    val center = Offset((size.width - wide) * across / 100f + wide / 2, size.height / 2)
    val half = (wide * ACROSS.x + size.height * ACROSS.y) / 2
    val stops = GLOSS.map { (at, opacity) -> at to Color.White.copy(alpha = opacity * strength) }.toTypedArray()
    drawRect(
        Brush.linearGradient(*stops, start = center - ACROSS * half, end = center + ACROSS * half),
        blendMode = BlendMode.SrcAtop,
    )
}

/** What the reveal adds to the medal while it plays. Each is read while drawing, so a frame costs no layout. */
class MedalMotion(
    /** An extra turn about the vertical axis, in degrees. */
    val spin: () -> Float = { 0f },
    /** The one-off gleam as a CSS background position, or null when there is none. */
    val gleam: () -> Float? = { null },
    /** How strongly the tilt shine shows, 0 to 1. */
    val shine: () -> Float = { 1f },
)

/**
 * A collected medal that leans and shines as the phone tilts, and turns over when tapped. Both sides are flat images
 * turned about the vertical axis, so there is no 3D model.
 */
@Composable
fun FlippableMedal(
    landmarkId: String,
    name: String,
    modifier: Modifier = Modifier,
    rim: Dp = 4.dp,
    motion: MedalMotion = remember { MedalMotion() },
    hint: Boolean = true,
    enabled: Boolean = true,
) {
    var flipped by rememberSaveable(landmarkId) { mutableStateOf(false) }
    val still = reducedMotion()
    val turn by animateFloatAsState(
        if (flipped) 180f else 0f,
        if (still) snap() else tween(Motion.FLIP_MS, easing = Motion.flip),
        label = "flip",
    )
    val (shine, drag) = rememberShine(hint)
    val distance = 11f * LocalDensity.current.density
    // Which side faces the person.
    val back by remember(motion) { derivedStateOf { (turn + motion.spin()).mod(360f) in 90f..270f } }
    val label =
        if (flipped) "$name medal, back. Flip to the front" else "$name medal, front. Flip to see the back"

    Box(
        modifier
            .then(drag)
            .graphicsLayer {
                rotationY = turn + motion.spin() + if (still) 0f else shine.leanAcross * motion.shine()
                rotationX = if (still) 0f else shine.leanUp * motion.shine()
                cameraDistance = distance
            }.semantics { contentDescription = label }
            .clickable(enabled = enabled, role = Role.Button) { flipped = !flipped },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Past halfway the image is seen from behind, so it is turned again to read the right way round.
                    rotationY = if (back) 180f else 0f
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    val travel = shine.travel
                    val strength = motion.shine()
                    if (back) {
                        gloss(50f + 35f * travel, BACK_GLOSS * strength)
                    } else {
                        gloss(50f - 35f * travel, FRONT_GLOSS * strength)
                        val middle = Offset(size.width / 2, size.height * PICTURE_DOWN)
                        val picture =
                            Path().apply {
                                addOval(
                                    androidx.compose.ui.geometry
                                        .Rect(middle, size.width * PICTURE_RADIUS),
                                )
                            }
                        clipPath(picture) { gloss(50f + 32f * travel, PICTURE_GLOSS * strength) }
                        motion.gleam()?.let { gloss(it, 1f) }
                    }
                },
        ) {
            MedalImage(
                landmarkId,
                Modifier.fillMaxSize().padding(RIM_ROOM_DP.dp),
                back = back,
                maxPx = 1024,
                rim = rim,
            )
        }
    }
}
