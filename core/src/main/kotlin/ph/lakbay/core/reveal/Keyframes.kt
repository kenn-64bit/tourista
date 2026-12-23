package ph.lakbay.core.reveal

import kotlin.math.abs

private const val SOLVE_STEPS = 24

/** A CSS cubic-bezier timing curve through (0,0), ([x1], [y1]), ([x2], [y2]) and (1,1). */
class Ease(
    private val x1: Float,
    private val y1: Float,
    private val x2: Float,
    private val y2: Float,
) {
    fun at(progress: Float): Float {
        if (progress <= 0f) return 0f
        if (progress >= 1f) return 1f
        var low = 0f
        var high = 1f
        var t = progress
        repeat(SOLVE_STEPS) {
            val x = bezier(t, x1, x2)
            if (x < progress) low = t else high = t
            t = (low + high) / 2f
        }
        return bezier(t, y1, y2)
    }

    private fun bezier(
        t: Float,
        a: Float,
        b: Float,
    ): Float {
        val u = 1f - t
        return 3f * u * u * t * a + 3f * u * t * t * b + t * t * t
    }

    companion object {
        val LINEAR = Ease(0f, 0f, 1f, 1f)
        val IN = Ease(0.42f, 0f, 1f, 1f)
        val OUT = Ease(0f, 0f, 0.58f, 1f)
        val IN_OUT = Ease(0.42f, 0f, 0.58f, 1f)
    }
}

/** A value at a time in seconds. [ease] runs from this key to the next one. */
class Key(
    val at: Float,
    val value: Float,
    val ease: Ease = Ease.LINEAR,
)

/** One animated number. Before the first key and after the last it holds still. */
class Track(
    private vararg val keys: Key,
) {
    fun at(time: Float): Float {
        val next = keys.indexOfFirst { it.at > time }
        if (next == 0) return keys.first().value
        if (next < 0) return keys.last().value
        val from = keys[next - 1]
        val to = keys[next]
        val span = to.at - from.at
        if (abs(span) == 0f) return to.value
        return from.value + (to.value - from.value) * from.ease.at((time - from.at) / span)
    }
}
