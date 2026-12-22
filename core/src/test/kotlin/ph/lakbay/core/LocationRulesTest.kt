package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LocationRulesTest {
    // Sky Ranch: radius 300 m.
    private val lat = 14.0953
    private val lng = 120.9377
    private val radius = 300

    /** A phone position exactly [metres] due north of the landmark. */
    private fun north(
        metres: Double,
        accuracy: Double? = 5.0,
        mocked: Boolean? = false,
    ) = Fix(lat + Math.toDegrees(metres / Geo.EARTH_RADIUS_METRES), lng, accuracy, mocked)

    private fun check(fix: Fix?) = LocationRules.check(lat, lng, radius, fix)

    @Test
    fun noPositionIsNoLocationWithNoDistance() {
        assertEquals(LocationOutcome(ClaimStatus.NO_LOCATION, null), check(null))
    }

    @Test
    fun unusablePositionIsNoLocation() {
        listOf(
            Fix(Double.NaN, lng, 5.0, false),
            Fix(lat, Double.NaN, 5.0, false),
            Fix(91.0, lng, 5.0, false),
            Fix(lat, 181.0, 5.0, false),
            Fix(Double.POSITIVE_INFINITY, lng, 5.0, false),
        ).forEach { assertEquals(ClaimStatus.NO_LOCATION, check(it).status) }
    }

    @Test
    fun mockedPositionIsMockLocationAndStillLogsTheDistance() {
        val out = check(north(10.0, mocked = true))
        assertEquals(ClaimStatus.MOCK_LOCATION, out.status)
        assertEquals(10.0, out.distanceMetres!!, 0.01)
    }

    @Test
    fun missingMockedFlagIsTreatedAsMocked() {
        assertEquals(ClaimStatus.MOCK_LOCATION, check(north(10.0, mocked = null)).status)
    }

    @Test
    fun accuracyWorseThan150IsWeakButExactly150IsFine() {
        assertEquals(ClaimStatus.AWARDED, check(north(10.0, accuracy = 150.0)).status)
        assertEquals(ClaimStatus.WEAK_LOCATION, check(north(10.0, accuracy = 150.01)).status)
        assertEquals(ClaimStatus.WEAK_LOCATION, check(north(10.0, accuracy = 5_000.0)).status)
    }

    @Test
    fun missingOrNonsenseAccuracyIsWeak() {
        listOf(null, Double.NaN, -1.0, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
            assertEquals("accuracy $it", ClaimStatus.WEAK_LOCATION, check(north(10.0, accuracy = it)).status)
        }
    }

    @Test
    fun allowedDistanceIsRadiusPlusAccuracyUpTo75() {
        // accuracy 10 -> 310 m
        assertEquals(ClaimStatus.AWARDED, check(north(309.99, accuracy = 10.0)).status)
        assertEquals(ClaimStatus.TOO_FAR, check(north(310.01, accuracy = 10.0)).status)
        // accuracy 0 -> 300 m
        assertEquals(ClaimStatus.AWARDED, check(north(299.99, accuracy = 0.0)).status)
        assertEquals(ClaimStatus.TOO_FAR, check(north(300.01, accuracy = 0.0)).status)
        // accuracy 75 -> 375 m
        assertEquals(ClaimStatus.AWARDED, check(north(374.99, accuracy = 75.0)).status)
        assertEquals(ClaimStatus.TOO_FAR, check(north(375.01, accuracy = 75.0)).status)
    }

    @Test
    fun accuracyAllowanceIsCappedAt75() {
        listOf(76.0, 100.0, 150.0).forEach {
            assertEquals("accuracy $it", ClaimStatus.AWARDED, check(north(374.99, accuracy = it)).status)
            assertEquals("accuracy $it", ClaimStatus.TOO_FAR, check(north(375.01, accuracy = it)).status)
        }
    }

    @Test
    fun scanFromManilaIsTooFar() {
        val manila = Fix(14.5995, 120.9842, 8.0, false)
        val out = check(manila)
        assertEquals(ClaimStatus.TOO_FAR, out.status)
        assertTrue(out.distanceMetres!! > 50_000)
    }

    @Test
    fun checksRunInSpecOrder() {
        val far = 5_000.0
        assertEquals(ClaimStatus.NO_LOCATION, check(null).status)
        assertEquals(ClaimStatus.MOCK_LOCATION, check(north(far, accuracy = 500.0, mocked = true)).status)
        assertEquals(ClaimStatus.WEAK_LOCATION, check(north(far, accuracy = 500.0)).status)
        assertEquals(ClaimStatus.TOO_FAR, check(north(far)).status)
        assertEquals(ClaimStatus.AWARDED, check(north(1.0)).status)
    }

    @Test
    fun bigRadiusIsUsedForCorregidor() {
        val corregidor = LandmarkCatalogue.byId("corregidor")!!
        val at3400 =
            Fix(
                corregidor.latitude + Math.toDegrees(3_400.0 / Geo.EARTH_RADIUS_METRES),
                corregidor.longitude,
                5.0,
                false,
            )
        val out = LocationRules.check(corregidor.latitude, corregidor.longitude, corregidor.radiusMetres, at3400)
        assertEquals(ClaimStatus.AWARDED, out.status)
    }

    @Test
    fun movingAwayNeverTurnsTooFarBackIntoAwarded() {
        val random = Random(5)
        repeat(200) {
            val r = random.nextInt(50, 4_000)
            val accuracy = random.nextDouble(0.0, 150.0)
            var seenTooFar = false
            var metres = 0.0
            while (metres < r + 400) {
                val out = LocationRules.check(lat, lng, r, north(metres, accuracy))
                if (out.status == ClaimStatus.TOO_FAR) seenTooFar = true
                if (seenTooFar) assertEquals("r=$r acc=$accuracy at $metres", ClaimStatus.TOO_FAR, out.status)
                metres += random.nextDouble(1.0, 40.0)
            }
            assertTrue("never got far enough to be refused", seenTooFar)
        }
    }

    @Test
    fun betterAccuracyUpTo75NeverNarrowsTheCircleAndWorseNeverWidensIt() {
        val random = Random(9)
        repeat(300) {
            val metres = random.nextDouble(0.0, 700.0)
            val a1 = random.nextDouble(0.0, 75.0)
            val a2 = random.nextDouble(a1, 75.0)
            val s1 = LocationRules.check(lat, lng, radius, north(metres, a1)).status
            val s2 = LocationRules.check(lat, lng, radius, north(metres, a2)).status
            if (s1 == ClaimStatus.AWARDED) assertEquals(ClaimStatus.AWARDED, s2)
        }
    }

    @Test
    fun distanceIsReportedWheneverAValidPositionWasSent() {
        listOf(north(10.0, mocked = true), north(10.0, accuracy = 999.0), north(9_000.0), north(10.0)).forEach {
            assertNotNull(check(it).distanceMetres)
        }
        assertNull(check(null).distanceMetres)
    }
}
