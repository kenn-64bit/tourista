package ph.lakbay.core.gallery

import kotlin.math.atan2
import kotlin.math.sqrt

private const val REST_X = -0.35f
private const val ROLL_RANGE = 22f
private const val PITCH_RANGE = 28f
private const val DRIFT = 0.004f
private const val EASE = 0.12f
private const val LEAN_ACROSS = 11f
private const val LEAN_UP = 9f
private const val Y_SHARE = 0.4f
private const val HALF_TURN = 180.0

/** Where the shine is heading or showing. Both run from -1 to 1. */
data class ShinePoint(
    val x: Float,
    val y: Float,
) {
    /** How far the gloss has travelled. */
    val travel: Float get() = x + Y_SHARE * y

    /** Turn about the vertical axis, in degrees. */
    val leanAcross: Float get() = (x - REST_X) * LEAN_ACROSS

    /** Turn about the horizontal axis, in degrees. */
    val leanUp: Float get() = -y * LEAN_UP

    /** One frame closer to [target]. */
    fun toward(target: ShinePoint) = ShinePoint(x + (target.x - x) * EASE, y + (target.y - y) * EASE)

    companion object {
        val REST = ShinePoint(REST_X, 0f)
    }
}

/** Turns gravity readings into a shine target (design section 6.7). Angles are measured from the first reading. */
class TiltTracker {
    private var startRoll: Float? = null
    private var startPitch = 0f

    fun target(
        gx: Float,
        gy: Float,
        gz: Float,
    ): ShinePoint {
        val roll = degrees(atan2(-gx.toDouble(), sqrt((gy * gy + gz * gz).toDouble())))
        val pitch = degrees(atan2(gz.toDouble(), gy.toDouble()))
        val fromRoll = startRoll ?: roll.also { startPitch = pitch }
        val result =
            ShinePoint(
                (REST_X + (roll - fromRoll) / ROLL_RANGE).coerceIn(-1f, 1f),
                ((pitch - startPitch) / PITCH_RANGE).coerceIn(-1f, 1f),
            )
        // The starting angle drifts to how the phone is held now.
        startRoll = fromRoll + (roll - fromRoll) * DRIFT
        startPitch += (pitch - startPitch) * DRIFT
        return result
    }

    private fun degrees(radians: Double) = (radians * HALF_TURN / Math.PI).toFloat()
}
