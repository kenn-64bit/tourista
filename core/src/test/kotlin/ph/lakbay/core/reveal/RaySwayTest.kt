package ph.lakbay.core.reveal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RaySwayTest {
    @Test
    fun theRingTurnsSlowly() {
        assertEquals(0f, RaySway.turn(0f), 0f)
        assertEquals(5f, RaySway.turn(1f), 0.001f)
        assertEquals(0f, RaySway.turn(72f), 0.001f)
    }

    @Test
    fun spikesSwayWithinBoundsAndNotTogether() {
        for (step in 0..200) {
            for (index in 0 until 18) assertTrue(RaySway.reach(index, step / 10f) in 0.8f..1.2f)
        }
        assertNotEquals(RaySway.reach(0, 1f), RaySway.reach(1, 1f))
        assertNotEquals(RaySway.reach(0, 1f), RaySway.reach(0, 1.5f))
    }
}
