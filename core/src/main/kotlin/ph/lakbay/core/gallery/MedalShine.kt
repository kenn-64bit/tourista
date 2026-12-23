package ph.lakbay.core.gallery

import kotlin.math.atan2
import kotlin.math.exp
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
private const val SETTLE_SECONDS = 0.12f
private const val NANOS_PER_SECOND = 1_000_000_000f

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

    /** One frame closer to [target], covering [share] of the way. */
    fun toward(
        target: ShinePoint,
        share: Float = EASE,
    ) = ShinePoint(x + (target.x - x) * share, y + (target.y - y) * share)

    companion object {
        val REST = ShinePoint(REST_X, 0f)
    }
}

/**
 * Separates the slow pull of gravity from the shaking of a hand, for phones that only have an accelerometer. It goes
 * by the time between readings, so it behaves the same however often the sensor reports.
 */
class GravityFilter(
    private val settleSeconds: Float = SETTLE_SECONDS,
) {
    private var held: FloatArray? = null
    private var last = 0L

    fun smooth(
        x: Float,
        y: Float,
        z: Float,
        timeNanos: Long,
    ): FloatArray {
        val from = held
        val seconds = ((timeNanos - last) / NANOS_PER_SECOND).coerceAtLeast(0f)
        last = timeNanos
        // The first reading is taken as it is, so the medal does not swing in from nowhere.
        val share = if (from == null) 1f else 1f - exp(-seconds / settleSeconds)
        val next = from ?: floatArrayOf(x, y, z)
        next[0] += (x - next[0]) * share
        next[1] += (y - next[1]) * share
        next[2] += (z - next[2]) * share
        held = next
        return next.copyOf()
    }
}

/**
 * Turns gravity readings into a shine target (design section 6.7). Angles are measured from the first reading. Past the
 * end of the range the starting angle is pulled along, so turning back moves the shine at once. With [sameBothSides],
 * rolling either way has the room of the shorter side.
 */
class TiltTracker(
    sameBothSides: Boolean = false,
) {
    private val leftmost = -(1f + REST_X) * ROLL_RANGE
    private val rightmost = if (sameBothSides) -leftmost else (1f - REST_X) * ROLL_RANGE
    private var startRoll: Float? = null
    private var startPitch = 0f

    fun target(
        gx: Float,
        gy: Float,
        gz: Float,
    ): ShinePoint {
        val roll = degrees(atan2(-gx.toDouble(), sqrt((gy * gy + gz * gz).toDouble())))
        // Measured against both other axes: against gy alone it jumps about once the phone is rolled onto its side.
        val pitch = degrees(atan2(gz.toDouble(), sqrt((gx * gx + gy * gy).toDouble())))
        val from = startRoll ?: roll.also { startPitch = pitch }
        val fromRoll = from.coerceIn(roll - rightmost, roll - leftmost)
        startPitch = startPitch.coerceIn(pitch - PITCH_RANGE, pitch + PITCH_RANGE)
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
