package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Edge cases found by review: the exact distance limit, the antipode clamp and window overflow. */
class EdgeCasesTest {
    private val lat = 14.0953
    private val lng = 120.9377

    @Test
    fun aPhoneExactlyOnTheLimitIsAcceptedAndAHairBeyondItIsRefused() {
        // Choose the accuracy so that radius + accuracy equals the computed distance to the last bit.
        val fixLat = lat + Math.toDegrees(310.0 / Geo.EARTH_RADIUS_METRES)
        val distance = Geo.distanceMetres(lat, lng, fixLat, lng)
        val radius = 300
        val accuracy = distance - radius
        assertTrue("setup: limit must equal the distance exactly", radius + accuracy == distance)
        val onLimit = LocationRules.check(lat, lng, radius, Fix(fixLat, lng, accuracy, false))
        assertEquals(ClaimStatus.AWARDED, onLimit.status)
        val hairBeyond = LocationRules.check(lat, lng, radius, Fix(fixLat, lng, accuracy - 1e-6, false))
        assertEquals(ClaimStatus.TOO_FAR, hairBeyond.status)
    }

    @Test
    fun antipodalPointsNeverGiveNaN() {
        // For these pairs the haversine intermediate comes out as 1.0000000000000002 in double arithmetic (the first
        // three on the JVM, the rest in CPython). The result must stay finite. The clamp in Geo is defensive: sqrt
        // rounds 1.0000000000000002 back to 1.0, so removing it is not detectable by any input found.
        listOf(
            doubleArrayOf(84.19606369634172, -177.79781438432593, -84.19606369634172, 2.2021856156740682),
            doubleArrayOf(28.780687564815594, -123.57111939485534, -28.780687564815594, 56.428880605144656),
            doubleArrayOf(87.17810412047308, -105.57449735021736, -87.17810412047308, 74.42550264978264),
            doubleArrayOf(69.51232454868148, 86.5812282599507, -69.51232454868148, -93.4187717400493),
            doubleArrayOf(-85.74577602624232, -40.83944228587086, 85.74577602624232, 139.16055771412914),
            doubleArrayOf(70.33826301395496, 23.200859966471057, -70.33826301395496, -156.79914003352894),
        ).forEach {
            val d = Geo.distanceMetres(it[0], it[1], it[2], it[3])
            assertFalse("NaN for ${it.toList()}", d.isNaN())
            assertEquals(Math.PI * Geo.EARTH_RADIUS_METRES, d, 1.0)
        }
    }

    @Test
    fun windowAgeNeverOverflows() {
        assertFalse(QrWindow.isAccepted(Long.MIN_VALUE, Long.MAX_VALUE))
        assertFalse(QrWindow.isAccepted(Long.MAX_VALUE, Long.MIN_VALUE))
        assertTrue(QrWindow.isAccepted(Long.MAX_VALUE, Long.MAX_VALUE))
        assertTrue(QrWindow.isAccepted(Long.MIN_VALUE + 2, Long.MIN_VALUE))
    }

    @Test
    fun extremeTimesDoNotThrow() {
        QrWindow.of(Long.MIN_VALUE)
        QrWindow.of(Long.MAX_VALUE)
    }
}
