package ph.lakbay.core.gallery

import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.LandmarkCatalogue

class OfflineAreaTest {
    @Test
    fun everyLandmarkIsInside() {
        LandmarkCatalogue.landmarks.forEach {
            assertTrue(it.name, it.latitude in OfflineArea.SOUTH..OfflineArea.NORTH)
            assertTrue(it.name, it.longitude in OfflineArea.WEST..OfflineArea.EAST)
        }
    }

    @Test
    fun theDownloadStaysWithinTheTileLimit() {
        assertTrue(OfflineArea.tileCount() in 1..OfflineArea.MAX_TILES)
    }
}
