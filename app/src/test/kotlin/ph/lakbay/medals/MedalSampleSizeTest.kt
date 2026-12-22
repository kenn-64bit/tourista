package ph.lakbay.medals

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.lakbay.medals.ui.sampleSizeFor

class MedalSampleSizeTest {
    @Test
    fun scalesDownByPowersOfTwoWithoutGoingBelowTheRequestedSize() {
        assertEquals(1, sampleSizeFor(1024))
        assertEquals(1, sampleSizeFor(600))
        assertEquals(2, sampleSizeFor(512))
        assertEquals(4, sampleSizeFor(256))
        assertEquals(2, sampleSizeFor(300))
    }

    @Test
    fun zeroOrNegativeSizeDoesNotCrashAndNeverExceedsTheSource() {
        assertEquals(1024, sampleSizeFor(1))
        assertEquals(1024, sampleSizeFor(0))
        assertEquals(1024, sampleSizeFor(-5))
    }
}
