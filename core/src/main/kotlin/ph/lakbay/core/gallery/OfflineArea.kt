package ph.lakbay.core.gallery

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * The part of the map that can be saved on the phone: Cavite, with every landmark in it. OpenFreeMap allows a saved
 * download of at most [MAX_TILES] tiles and [MAX_BYTES] bytes.
 */
object OfflineArea {
    const val SOUTH = 14.05
    const val WEST = 120.52
    const val NORTH = 14.50
    const val EAST = 121.05
    const val MIN_ZOOM = 8
    const val MAX_ZOOM = 14
    const val MAX_TILES = 3_000
    const val MAX_BYTES = 50L * 1_000_000

    fun tileCount(): Int =
        (MIN_ZOOM..MAX_ZOOM).sumOf { zoom ->
            (column(EAST, zoom) - column(WEST, zoom) + 1) * (row(SOUTH, zoom) - row(NORTH, zoom) + 1)
        }

    private fun column(
        longitude: Double,
        zoom: Int,
    ) = floor((longitude + 180) / 360 * (1 shl zoom)).toInt()

    private fun row(
        latitude: Double,
        zoom: Int,
    ): Int {
        val radians = latitude * PI / 180
        return floor((1 - ln(tan(radians) + 1 / cos(radians)) / PI) / 2 * (1 shl zoom)).toInt()
    }
}
