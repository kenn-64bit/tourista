package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SunlightTest {
    @Test
    fun theLightIsBroadAndSoft() {
        for (beam in Sunlight.beams) {
            assertTrue(beam.width >= 0.3f)
            assertTrue(beam.strength in 0f..0.6f)
        }
    }

    @Test
    fun theLightRestsInPlaceAndAnswersBothSidesAlike() {
        val rest = ShinePoint.REST
        assertEquals(0f to 0f, lightShift(rest))
        assertEquals(
            -lightShift(rest.copy(x = rest.x - 0.3f)).first,
            lightShift(rest.copy(x = rest.x + 0.3f)).first,
            0.001f,
        )
        assertEquals(1f, lightShift(ShinePoint(1f, 0f)).first, 0f)
        assertEquals(-1f, lightShift(ShinePoint(-1f, 0f)).first, 0.001f)
        assertEquals(0.5f, lightShift(rest.copy(y = 0.5f)).second, 0f)
    }
}
