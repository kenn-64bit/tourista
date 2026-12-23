package ph.lakbay.medals.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ph.lakbay.core.gallery.GravityFilter
import ph.lakbay.core.gallery.ShinePoint
import ph.lakbay.core.gallery.TiltTracker
import kotlin.math.exp

private const val SENSOR_PERIOD_US = 16_000
private const val SETTLE_SECONDS = 0.05f
private const val FOLLOW_SECONDS = 0.045f
private const val NANOS = 1_000_000_000f

private val GLOSS =
    listOf(0.39f to 0f, 0.44f to 0.25f, 0.49f to 1f, 0.51f to 0.9f, 0.55f to 0.25f) +
        listOf(0.58f to 0f, 0.6f to 0f, 0.62f to 0.4f, 0.64f to 0f)

/** The angle of the gloss, 112 degrees as CSS counts them, as a direction. */
private val ACROSS = Offset(0.927f, 0.375f)

/**
 * The shine as it shows now, with what to add to the thing that shines. It follows the phone's tilt: from the gravity
 * sensor where there is one, else from the accelerometer, else from a dragging finger.
 */
@Composable
fun rememberTiltShine(): Pair<State<ShinePoint>, Modifier> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = reducedMotion()
    val shown = remember { mutableStateOf(ShinePoint.REST) }
    val target = remember { arrayOf(ShinePoint.REST) }
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    // Many cheaper phones have no gravity sensor, only the accelerometer it would be worked out from.
    val sensor =
        remember {
            manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        }

    if (!still) {
        LaunchedEffect(lifecycle) {
            // Only while the page is on screen.
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val tracker = TiltTracker(sameBothSides = true)
                val filter = GravityFilter(SETTLE_SECONDS)
                val listener =
                    object : SensorEventListener {
                        override fun onSensorChanged(event: SensorEvent) {
                            val raw = event.values
                            val down =
                                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                                    filter.smooth(raw[0], raw[1], raw[2], event.timestamp)
                                } else {
                                    raw
                                }
                            val next = tracker.target(down[0], down[1], down[2])
                            target[0] = next
                        }

                        override fun onAccuracyChanged(
                            changed: Sensor,
                            accuracy: Int,
                        ) = Unit
                    }
                if (sensor != null) manager.registerListener(listener, sensor, SENSOR_PERIOD_US)
                try {
                    var last = -1L
                    while (true) {
                        withFrameNanos { now ->
                            // By the time since the last frame, so a slow frame does not leave the shine behind.
                            val seconds = if (last < 0) 0f else (now - last) / NANOS
                            last = now
                            shown.value = shown.value.toward(target[0], 1f - exp(-seconds / FOLLOW_SECONDS))
                        }
                    }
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
fun DrawScope.tiltGloss(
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
