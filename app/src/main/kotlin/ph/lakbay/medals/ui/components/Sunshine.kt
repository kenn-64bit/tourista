package ph.lakbay.medals.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ph.lakbay.core.gallery.ShinePoint
import ph.lakbay.core.gallery.Sunlight
import ph.lakbay.core.gallery.lightShift
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Silver: a near-white with a little blue, over a cooler grey that gives the light an edge on pale parts. */
private val SILVER = Color(0xFFEEF3FA)
private val SILVER_EDGE = Color(0xFFA9B6C8)
private const val NANOS = 1_000_000_000f
private const val HALF_TURN = 180f

/** How far a full tilt carries the light, in half-widths of the medal. */
private const val TILT_REACH = 0.5f

/** How much stronger the bands are drawn than they were laid out. */
private const val BEAM_BOOST = 1.35f

/** Seconds that keep counting while the page is on screen, for things that never quite hold still. */
@Composable
fun rememberSeconds(): State<Float> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val still = reducedMotion()
    val seconds = remember { mutableFloatStateOf(0f) }
    if (!still) {
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = -1L
                while (true) {
                    withFrameNanos { now ->
                        if (last >= 0) seconds.floatValue += (now - last) / NANOS
                        last = now
                    }
                }
            }
        }
    }
    return seconds
}

/** Sunlight on whatever is already drawn in this layer: a silver hot spot and broad bands of light. */
fun DrawScope.sunshine(
    shine: ShinePoint,
    strength: Float,
) {
    if (strength <= 0f) return
    val half = size.minDimension / 2
    val middle = Offset(size.width / 2, size.height / 2)

    val (right, down) = lightShift(shine)

    // The hot spot sits on the side of the medal that is tipped toward the light.
    val spot = middle + Offset(-right * TILT_REACH * half, (-0.35f - down * TILT_REACH) * half)
    drawRect(
        Brush.radialGradient(
            0f to SILVER.copy(alpha = 0.32f * strength),
            0.55f to SILVER.copy(alpha = 0.08f * strength),
            1f to Color.Transparent,
            center = spot,
            radius = half * 1.7f,
        ),
        blendMode = BlendMode.SrcAtop,
    )

    val radians = Sunlight.SLANT * PI.toFloat() / HALF_TURN
    val across = Offset(cos(radians), sin(radians))
    for (beam in Sunlight.beams) {
        val center = middle + across * ((beam.at - (right + down) * TILT_REACH * beam.speed) * half)
        val reach = across * (beam.width * half)
        val lit = (beam.strength * BEAM_BOOST).coerceAtMost(1f) * strength
        drawRect(
            Brush.linearGradient(
                0f to Color.Transparent,
                0.28f to SILVER_EDGE.copy(alpha = lit * 0.3f),
                0.5f to SILVER.copy(alpha = lit),
                0.72f to SILVER_EDGE.copy(alpha = lit * 0.3f),
                1f to Color.Transparent,
                start = center - reach,
                end = center + reach,
            ),
            blendMode = BlendMode.SrcAtop,
        )
    }
}
