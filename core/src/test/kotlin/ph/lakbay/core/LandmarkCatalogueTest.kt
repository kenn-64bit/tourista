package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the catalogue against the table in LAKBAY_FINAL.md sections 3 and 4. */
class LandmarkCatalogueTest {
    private class Row(
        line: String,
    ) {
        private val f = line.split("|")
        val id = f[0]
        val name = f[1]
        val town = f[2]
        val lat = f[3].toDouble()
        val lng = f[4].toDouble()
        val radius = f[5].toInt()
        val shape = MedalShape.valueOf(f[6])
        val colour = f[7]
    }

    // id | name | town | latitude | longitude | radius (m) | shape | field colour
    private val spec =
        listOf(
            "aguinaldo-shrine|Aguinaldo Shrine|Kawit|14.4451|120.9070|150|HEXAGON|#5E1220",
            "tagaytay-picnic-grove|Tagaytay Ridge & Picnic Grove|Tagaytay City|14.1247|120.9978|500|ROUND|#12547A",
            "corregidor|Corregidor Island|Cavite City|14.3882|120.5906|3500|HEXAGON|#13233F",
            "sky-ranch|Sky Ranch Tagaytay|Tagaytay City|14.0953|120.9377|300|ROUND|#5A2EA6",
            "peoples-park|People's Park in the Sky|Tagaytay City|14.1417|121.0219|300|ROUND|#203A68",
            "kaybiang-tunnel|Kaybiang Tunnel|Ternate and Maragondon|14.2342|120.6341|400|HEXAGON|#1C1F24",
            "pico-de-loro|Mt. Pico de Loro|Maragondon and Ternate|14.2139|120.6462|400|HEXAGON|#3B2347",
            "katungkulan-beach|Boracay de Cavite|Ternate|14.2670|120.6290|400|ROUND|#0C6170",
            "bonifacio-trial-house|Bonifacio Trial House|Maragondon|14.2743|120.7370|120|HEXAGON|#2F1B19",
            "balite-falls|Balite Falls|Amadeo|14.2110|120.9224|250|ROUND|#143F2B",
        ).map(::Row)

    @Test
    fun hasTenLandmarksNumberedOneToTenInSpecOrder() {
        val all = LandmarkCatalogue.landmarks
        assertEquals(10, all.size)
        assertEquals((1..10).toList(), all.map { it.number })
        assertEquals(spec.map { it.id }, all.map { it.id })
    }

    @Test
    fun everyRowMatchesTheSpecTable() {
        LandmarkCatalogue.landmarks.zip(spec).forEach { (actual, want) ->
            assertEquals(want.name, actual.name)
            assertEquals(want.town, actual.town)
            assertEquals(want.lat, actual.latitude, 0.0)
            assertEquals(want.lng, actual.longitude, 0.0)
            assertEquals(want.radius, actual.radiusMetres)
            assertEquals(want.shape, actual.shape)
            assertEquals(want.colour, actual.fieldColorHex)
        }
    }

    @Test
    fun shapesAlternateAsFiveRoundAndFiveHexagon() {
        val shapes = LandmarkCatalogue.landmarks.groupingBy { it.shape }.eachCount()
        assertEquals(5, shapes[MedalShape.ROUND])
        assertEquals(5, shapes[MedalShape.HEXAGON])
    }

    @Test
    fun idsAreUniqueAndUseOnlyLowercaseLettersAndHyphens() {
        val ids = LandmarkCatalogue.landmarks.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { Regex("[a-z]+(-[a-z]+)*").matches(it) })
    }

    @Test
    fun everyLandmarkBelongsToAKnownRegionAndHasADescription() {
        val regionIds = LandmarkCatalogue.regions.map { it.id }.toSet()
        LandmarkCatalogue.landmarks.forEach {
            assertTrue(it.regionId in regionIds)
            assertTrue(it.description.length > 40)
        }
    }

    @Test
    fun assetNamesFollowTheLandmarkId() {
        val sky = LandmarkCatalogue.byId("sky-ranch")
        assertNotNull(sky)
        assertEquals("medals/sky-ranch.webp", sky!!.frontAsset)
        assertEquals("medals/sky-ranch-back.webp", sky.backAsset)
    }

    @Test
    fun unknownIdIsNull() {
        assertNull(LandmarkCatalogue.byId("nowhere"))
    }
}
