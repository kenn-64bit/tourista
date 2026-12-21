package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LandmarksTest {
    @Test
    fun versionOneHasTenLandmarks() {
        assertEquals(10, LANDMARK_COUNT)
    }
}
