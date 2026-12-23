package ph.lakbay.core.reveal

import kotlin.math.sin

private const val SPIN_DEGREES_PER_SECOND = 5f
private const val SLOW_SWAY = 0.14f
private const val QUICK_SWAY = 0.06f

/** How the spikes behind the medal keep moving: each one grows and shrinks on its own while the ring turns. */
object RaySway {
    /** How far the ring has turned, in degrees. */
    fun turn(seconds: Float) = seconds * SPIN_DEGREES_PER_SECOND % 360f

    /** The length of spike number [index], as a share of the length it was drawn with. */
    fun reach(
        index: Int,
        seconds: Float,
    ): Float {
        val slow = sin(seconds * (1.7f + 0.23f * (index % 5)) + index * 2.4f)
        val quick = sin(seconds * (4.1f + 0.31f * (index % 3)) + index * 1.3f)
        return 1f + SLOW_SWAY * slow + QUICK_SWAY * quick
    }
}
