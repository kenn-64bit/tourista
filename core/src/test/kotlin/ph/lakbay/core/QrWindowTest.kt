package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrWindowTest {
    @Test
    fun windowChangesEveryFifteenSecondsOnTheSecond() {
        assertEquals(0L, QrWindow.of(0))
        assertEquals(0L, QrWindow.of(14_999))
        assertEquals(1L, QrWindow.of(15_000))
        assertEquals(1L, QrWindow.of(29_999))
        assertEquals(2L, QrWindow.of(30_000))
    }

    @Test
    fun timesBeforeTheEpochRoundDown() {
        assertEquals(-1L, QrWindow.of(-1))
        assertEquals(-1L, QrWindow.of(-15_000))
        assertEquals(-2L, QrWindow.of(-15_001))
    }

    @Test
    fun acceptedAgeIsMinusOneToTwoWindows() {
        val now = 1_000L
        assertTrue("one window ahead", QrWindow.isAccepted(now, now + 1))
        assertTrue("current", QrWindow.isAccepted(now, now))
        assertTrue("one old", QrWindow.isAccepted(now, now - 1))
        assertTrue("two old", QrWindow.isAccepted(now, now - 2))
        assertFalse("three old", QrWindow.isAccepted(now, now - 3))
        assertFalse("two ahead", QrWindow.isAccepted(now, now + 2))
        assertFalse("far ahead", QrWindow.isAccepted(now, now + 1_000_000))
        assertFalse("far behind", QrWindow.isAccepted(now, 0))
    }

    @Test
    fun aPhotoOfACodeStopsWorkingWithinAMinute() {
        // A code made in window W is good through window W + 2, so for 45 seconds from the start of W at most.
        val made = QrWindow.of(1_790_000_000_000L)
        val start = made * QrWindow.SECONDS * 1000
        assertTrue(QrWindow.isAccepted(QrWindow.of(start + 44_999), made))
        assertFalse(QrWindow.isAccepted(QrWindow.of(start + 45_000), made))
        assertFalse(QrWindow.isAccepted(QrWindow.of(start + 60_000), made))
    }
}
