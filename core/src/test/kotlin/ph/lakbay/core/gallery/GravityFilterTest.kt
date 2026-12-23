package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SECOND = 1_000_000_000L

class GravityFilterTest {
    private fun afterTurning(readingsPerSecond: Int): Float {
        val filter = GravityFilter()
        filter.smooth(0f, 9.8f, 0f, 0L)
        var x = 0f
        for (i in 1..readingsPerSecond / 5) x = filter.smooth(5f, 8f, 0f, i * SECOND / readingsPerSecond)[0]
        return x
    }

    @Test
    fun theFirstReadingIsTakenAsItIs() {
        assertEquals(3f, GravityFilter().smooth(3f, 8f, 4f, SECOND)[0], 0f)
    }

    @Test
    fun aSteadyTiltIsReached() {
        val filter = GravityFilter()
        filter.smooth(0f, 9.8f, 0f, 0L)
        assertEquals(5f, filter.smooth(5f, 8f, 0f, 2 * SECOND)[0], 0.01f)
    }

    @Test
    fun aSuddenShakeIsDamped() {
        val filter = GravityFilter()
        filter.smooth(0f, 9.8f, 0f, 0L)
        assertTrue(filter.smooth(20f, 9.8f, 0f, SECOND / 100)[0] < 2f)
    }

    @Test
    fun theSensorSpeedDoesNotChangeTheResult() {
        assertEquals(afterTurning(50), afterTurning(200), 0.01f)
    }
}
