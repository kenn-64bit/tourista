package ph.lakbay.medals.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.QrCode
import ph.lakbay.core.QrParser
import ph.lakbay.core.QrWindow

class DemoCodesTest {
    @Test
    fun everyLandmarkHasATabletAndASignWithUniqueStableIds() {
        val ids =
            LandmarkCatalogue.landmarks.flatMap {
                listOf(DemoCodes.idFor(it.id, true), DemoCodes.idFor(it.id, false))
            }
        assertEquals(20, ids.toSet().size)
        assertEquals(
            ids,
            LandmarkCatalogue.landmarks.flatMap {
                listOf(DemoCodes.idFor(it.id, true), DemoCodes.idFor(it.id, false))
            },
        )
        ids.forEach { assertNotNull(DemoCodes.station(it)) }
        assertNull(DemoCodes.station("11111111-2222-3333-4444-555555555555"))
    }

    @Test
    fun payloadsAreWellFormedLakbayCodesThatPointAtTheRightStation() {
        LandmarkCatalogue.landmarks.forEach { l ->
            val sign = QrParser.parse(DemoCodes.printedPayload(l.id)) as QrCode.Printed
            val s = DemoCodes.station(sign.stationId)!!
            assertEquals(l.id, s.landmarkId)
            assertTrue(s.printed)
            val t = QrParser.parse(DemoCodes.tabletPayload(l.id, 1_790_000_000_000L)) as QrCode.Changing
            assertEquals(119_333_333L, t.window)
            assertEquals(QrWindow.of(1_790_000_000_000L), t.window)
            assertEquals(l.id, DemoCodes.station(t.stationId)!!.landmarkId)
        }
    }

    @Test
    fun placeholderSignatureIsTheRightShapeButNotASecret() {
        assertEquals(22, DemoCodes.PLACEHOLDER_SIGNATURE.length)
        assertTrue(DemoCodes.PLACEHOLDER_SIGNATURE.all { it.isLetterOrDigit() })
    }
}
