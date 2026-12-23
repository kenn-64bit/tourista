package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MedalShineTest {
    @Test
    fun howThePhoneIsFirstHeldIsAtRest() {
        val first = TiltTracker().target(1f, 7f, 6f)
        assertEquals(ShinePoint.REST, first)
        assertEquals(0f, first.leanAcross, 0.001f)
    }

    @Test
    fun rollingMovesTheShineAndIsHeldInRange() {
        val tracker = TiltTracker()
        tracker.target(0f, 7f, 7f)
        val rolled = tracker.target(-9f, 3f, 3f)
        assertEquals(1f, rolled.x, 0.001f)
        assertTrue(rolled.leanAcross > 0f)
    }

    @Test
    fun eachFrameMovesPartOfTheWay() {
        val next = ShinePoint(0f, 0f).toward(ShinePoint(1f, -1f))
        assertEquals(0.12f, next.x, 0.001f)
        assertEquals(-0.12f, next.y, 0.001f)
    }
}
