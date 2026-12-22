package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.CatalogueLandmark

class GalleryTest {
    private fun server(
        id: String,
        order: Int,
        earnedAt: Long? = null,
        open: Boolean = true,
    ): CatalogueLandmark {
        val l = LandmarkCatalogue.byId(id) ?: error(id)
        return CatalogueLandmark(
            id,
            l.regionId,
            l.name,
            l.town,
            l.description,
            l.latitude,
            l.longitude,
            l.radiusMetres,
            order,
            open,
            earnedAt != null,
            earnedAt,
            null,
            null,
        )
    }

    private fun catalogue(vararg l: CatalogueLandmark) = Catalogue(emptyList(), l.toList())

    @Test
    fun `entries follow the server order and join the medal design`() {
        val entries =
            Gallery.entries(catalogue(server("sky-ranch", 4), server("aguinaldo-shrine", 1), server("corregidor", 3)))
        assertEquals(listOf("aguinaldo-shrine", "corregidor", "sky-ranch"), entries.map { it.id })
        assertEquals(LandmarkCatalogue.byId("corregidor"), entries[1].landmark)
    }

    @Test
    fun `a landmark this app has no artwork for is left out`() {
        val unknown = server("sky-ranch", 2).copy(id = "new-place-from-the-future")
        val entries = Gallery.entries(catalogue(server("aguinaldo-shrine", 1), unknown))
        assertEquals(listOf("aguinaldo-shrine"), entries.map { it.id })
    }

    @Test
    fun `equal sort orders fall back to id so the list never shuffles`() {
        val a = Gallery.entries(catalogue(server("sky-ranch", 1), server("corregidor", 1)))
        val b = Gallery.entries(catalogue(server("corregidor", 1), server("sky-ranch", 1)))
        assertEquals(a.map { it.id }, b.map { it.id })
        assertEquals(listOf("corregidor", "sky-ranch"), a.map { it.id })
    }

    @Test
    fun `progress counts earned out of listed`() {
        val entries =
            Gallery.entries(
                catalogue(server("aguinaldo-shrine", 1, 5L), server("corregidor", 3), server("sky-ranch", 4, 9L)),
            )
        val progress = Gallery.progress(entries)
        assertEquals(2, progress.earned)
        assertEquals(3, progress.total)
        assertEquals("2 of 3 collected", progress.text)
        assertFalse(progress.complete)
    }

    @Test
    fun `progress is complete only when something is listed and all of it is earned`() {
        assertFalse(Gallery.progress(emptyList()).complete)
        assertEquals("0 of 0 collected", Gallery.progress(emptyList()).text)
        val all = Gallery.entries(catalogue(server("aguinaldo-shrine", 1, 1L), server("corregidor", 3, 2L)))
        assertTrue(Gallery.progress(all).complete)
    }

    @Test
    fun `locked is the opposite of earned`() {
        val entries = Gallery.entries(catalogue(server("aguinaldo-shrine", 1, 1L), server("corregidor", 3)))
        assertFalse(entries[0].locked)
        assertTrue(entries[1].locked)
    }

    @Test
    fun `the medal case holds only earned medals, oldest first`() {
        val entries =
            Gallery.entries(
                catalogue(server("aguinaldo-shrine", 1, 900L), server("corregidor", 3), server("sky-ranch", 4, 100L)),
            )
        assertEquals(listOf("sky-ranch", "aguinaldo-shrine"), Gallery.medalCase(entries).map { it.id })
    }

    @Test
    fun `medals earned at the same moment keep the landmark order`() {
        val entries = Gallery.entries(catalogue(server("sky-ranch", 4, 50L), server("corregidor", 3, 50L)))
        assertEquals(listOf("corregidor", "sky-ranch"), Gallery.medalCase(entries).map { it.id })
    }

    @Test
    fun `an empty catalogue gives an empty gallery`() {
        assertTrue(Gallery.entries(catalogue()).isEmpty())
        assertTrue(Gallery.medalCase(emptyList()).isEmpty())
    }

    // ---- map bounds

    @Test
    fun `no pins means no bounds`() = assertNull(MapView.boundsOf(emptyList()))

    @Test
    fun `bounds hold every pin`() {
        val pins = LandmarkCatalogue.landmarks.map { it.latitude to it.longitude }
        val b = MapView.boundsOf(pins)!!
        for ((lat, lng) in pins) {
            assertTrue(lat in b.south..b.north)
            assertTrue(lng in b.west..b.east)
        }
    }

    @Test
    fun `one pin gets a minimum size box centred on it`() {
        val b = MapView.boundsOf(listOf(14.5 to 120.9))!!
        assertEquals(MapView.MIN_SPAN_DEGREES, b.north - b.south, 1e-9)
        assertEquals(MapView.MIN_SPAN_DEGREES, b.east - b.west, 1e-9)
        assertEquals(14.5, b.centerLatitude, 1e-9)
        assertEquals(120.9, b.centerLongitude, 1e-9)
    }

    @Test
    fun `a narrow box is widened only in the narrow direction`() {
        val b = MapView.boundsOf(listOf(14.0 to 120.0, 15.0 to 120.001))!!
        assertEquals(1.0, b.north - b.south, 1e-9)
        assertEquals(MapView.MIN_SPAN_DEGREES, b.east - b.west, 1e-9)
    }

    // ---- directions

    @Test
    fun `directions open a maps app at the landmark with its name`() {
        val l = LandmarkCatalogue.byId("tagaytay-picnic-grove")!!
        val uri = Directions.geoUri(l)
        assertTrue(uri, uri.startsWith("geo:${"%.6f".format(java.util.Locale.US, l.latitude)},"))
        assertTrue(uri, uri.endsWith("(Tagaytay%20Ridge%20%26%20Picnic%20Grove)"))
    }

    @Test
    fun `directions use a dot for decimals whatever the phone language`() {
        val saved = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val l = LandmarkCatalogue.byId("aguinaldo-shrine")!!
            assertTrue(Directions.geoUri(l), Directions.geoUri(l).startsWith("geo:14.445100,120.907000?"))
            assertEquals(
                "https://www.google.com/maps/dir/?api=1&destination=14.445100,120.907000",
                Directions.webUrl(l),
            )
        } finally {
            java.util.Locale.setDefault(saved)
        }
    }

    @Test
    fun `every landmark gives a link with no spaces or raw ampersands in the label`() {
        for (l in LandmarkCatalogue.landmarks) {
            val label = Directions.geoUri(l).substringAfter('(')
            assertFalse(label, ' ' in label || '&' in label)
        }
    }
}
