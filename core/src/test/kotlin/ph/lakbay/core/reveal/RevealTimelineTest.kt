package ph.lakbay.core.reveal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealTimelineTest {
    @Test
    fun aTrackHoldsOutsideItsKeysAndMovesBetweenThem() {
        val track = Track(Key(1f, 10f), Key(3f, 20f))
        assertEquals(10f, track.at(0f), 0.001f)
        assertEquals(15f, track.at(2f), 0.01f)
        assertEquals(20f, track.at(9f), 0.001f)
    }

    @Test
    fun aCurveStartsAndEndsWhereItShould() {
        assertEquals(0f, Ease.IN_OUT.at(0f), 0.001f)
        assertEquals(0.5f, Ease.IN_OUT.at(0.5f), 0.01f)
        assertEquals(1f, Ease.IN_OUT.at(1f), 0.001f)
    }

    @Test
    fun theLastFrameShowsTheMedalAndText() {
        val end = RevealTimeline.END
        assertEquals(0f, RevealTimeline.medalY.at(end), 0.001f)
        assertEquals(1f, RevealTimeline.medalScale.at(end), 0.001f)
        assertEquals(360f, RevealTimeline.medalTurn.at(end), 0.001f)
        for (block in 0..3) assertEquals(1f, RevealTimeline.textIn(block, end), 0.001f)
        assertEquals(0f, RevealTimeline.flash.at(end), 0.001f)
        assertEquals(1.25f, RevealTimeline.panDown.at(end), 0.001f)
    }

    @Test
    fun theOutlineGoesFromCircleToDotToStar() {
        assertEquals(104f, RevealTimeline.outline(0f)[0], 0.001f)
        assertEquals(67f, RevealTimeline.outline(1f)[0], 0.001f)
        assertEquals(124f, RevealTimeline.outline(2f)[0], 0.001f)
    }

    @Test
    fun confettiStartsLateByItsDelayAndFallsOnce() {
        val piece = ConfettiPath(41f, 40f, -157f, 711f, -665f, 0.1f)
        assertFalse(piece.visible(6f))
        assertTrue(piece.visible(6.2f))
        assertFalse(piece.visible(RevealTimeline.END))
        assertEquals(41f, piece.x(7.3f), 0.001f)
    }
}
