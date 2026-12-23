package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class TiltRangeTest {
    private fun TiltTracker.rolled(degrees: Double): ShinePoint {
        val radians = Math.toRadians(degrees)
        return target((-9.8 * sin(radians)).toFloat(), (9.8 * cos(radians)).toFloat(), 0f)
    }

    @Test
    fun turningBackFromTooFarMovesTheShineAtOnce() {
        val tracker = TiltTracker(sameBothSides = true)
        tracker.rolled(0.0)
        val far = tracker.rolled(60.0)
        assertTrue(tracker.rolled(55.0).x < far.x - 0.1f)
    }

    @Test
    fun bothSidesHaveTheSameRoom() {
        val right = TiltTracker(sameBothSides = true).apply { rolled(0.0) }.rolled(60.0)
        val left = TiltTracker(sameBothSides = true).apply { rolled(0.0) }.rolled(-60.0)
        assertEquals(lightShift(right).first, -lightShift(left).first, 0.001f)
    }

    @Test
    fun aPhoneOnItsSideDoesNotJump() {
        val tracker = TiltTracker()
        tracker.target(9.8f, 0.05f, 0.05f)
        val first = tracker.target(9.8f, 0.05f, 0.05f)
        assertEquals(first.y, tracker.target(9.8f, -0.05f, 0.05f).y, 0.05f)
    }
}
