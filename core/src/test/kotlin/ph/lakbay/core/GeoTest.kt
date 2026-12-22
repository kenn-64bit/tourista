package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Reference distances were computed independently with Python's math module (haversine, R = 6371000 m). */
class GeoTest {
    private fun d(
        a: Pair<Double, Double>,
        b: Pair<Double, Double>,
    ) = Geo.distanceMetres(a.first, a.second, b.first, b.second)

    @Test
    fun samePointIsZero() {
        assertEquals(0.0, Geo.distanceMetres(14.4451, 120.9070, 14.4451, 120.9070), 0.0)
    }

    @Test
    fun oneDegreeOfLatitudeAndOfLongitudeAtTheEquator() {
        assertEquals(111_194.9266, Geo.distanceMetres(0.0, 0.0, 1.0, 0.0), 0.001)
        assertEquals(111_194.9266, Geo.distanceMetres(0.0, 0.0, 0.0, 1.0), 0.001)
    }

    @Test
    fun crossesTheAntimeridianTheShortWay() {
        assertEquals(22_238.9853, Geo.distanceMetres(0.0, 179.9, 0.0, -179.9), 0.001)
    }

    @Test
    fun matchesIndependentValuesForCaviteSites() {
        val manila = 14.5995 to 120.9842
        val aguinaldo = 14.4451 to 120.9070
        assertEquals(19_073.8837, d(manila, aguinaldo), 0.001)
        assertEquals(10_443.3049, d(14.0953 to 120.9377, 14.1417 to 121.0219), 0.001)
        assertEquals(34_656.6454, d(14.3882 to 120.5906, aguinaldo), 0.001)
    }

    @Test
    fun oneMetreNorthIsAboutOneMetre() {
        val lat = 14.4451 + 1 / 111_194.926644
        assertEquals(1.0, Geo.distanceMetres(14.4451, 120.9070, lat, 120.9070), 0.001)
    }

    @Test
    fun distanceIsSymmetricNeverNegativeAndNeverBeyondHalfTheEarth() {
        val random = Random(7)
        repeat(1000) {
            val a = random.nextDouble(-90.0, 90.0) to random.nextDouble(-180.0, 180.0)
            val b = random.nextDouble(-90.0, 90.0) to random.nextDouble(-180.0, 180.0)
            val ab = d(a, b)
            assertEquals(ab, d(b, a), 1e-6)
            assertTrue(ab >= 0.0)
            assertTrue(ab <= Math.PI * Geo.EARTH_RADIUS_METRES + 1e-6)
        }
    }

    @Test
    fun triangleInequalityHoldsOnRandomPoints() {
        val random = Random(11)
        repeat(1000) {
            val p = List(3) { random.nextDouble(-80.0, 80.0) to random.nextDouble(-180.0, 180.0) }
            assertTrue(d(p[0], p[2]) <= d(p[0], p[1]) + d(p[1], p[2]) + 1e-3)
        }
    }

    @Test
    fun polesAreHandled() {
        assertEquals(Math.PI * Geo.EARTH_RADIUS_METRES, Geo.distanceMetres(90.0, 0.0, -90.0, 0.0), 1e-3)
        assertEquals(0.0, Geo.distanceMetres(90.0, 10.0, 90.0, -170.0), 1e-3)
    }

    @Test
    fun positionValidity() {
        assertTrue(Geo.isValidPosition(14.4, 120.9))
        assertTrue(Geo.isValidPosition(-90.0, 180.0))
        assertFalse(Geo.isValidPosition(90.0001, 0.0))
        assertFalse(Geo.isValidPosition(0.0, 180.0001))
        assertFalse(Geo.isValidPosition(Double.NaN, 0.0))
        assertFalse(Geo.isValidPosition(0.0, Double.POSITIVE_INFINITY))
    }
}
