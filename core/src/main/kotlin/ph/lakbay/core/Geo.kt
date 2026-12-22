package ph.lakbay.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    /** Mean earth radius in metres. The server SQL uses the same value so both sides agree. */
    const val EARTH_RADIUS_METRES = 6_371_000.0

    /** Great-circle distance in metres (haversine). Correct across the antimeridian. */
    fun distanceMetres(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lng2 - lng1)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_RADIUS_METRES * asin(min(1.0, sqrt(h)))
    }

    fun isValidPosition(
        lat: Double,
        lng: Double,
    ): Boolean = lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0
}
