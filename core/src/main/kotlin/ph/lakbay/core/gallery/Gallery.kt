package ph.lakbay.core.gallery

import ph.lakbay.core.Landmark
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.CatalogueLandmark
import java.util.Locale

/** One landmark as the map, the grid and the medal case show it: the server's answer joined with the medal design. */
data class MedalEntry(
    val landmark: Landmark,
    val server: CatalogueLandmark,
) {
    val id: String get() = server.id
    val earned: Boolean get() = server.earned

    /** Locked means not collected yet: grey and faint, and it cannot flip. */
    val locked: Boolean get() = !server.earned
}

data class Progress(
    val earned: Int,
    val total: Int,
) {
    val text: String get() = "$earned of $total collected"
    val complete: Boolean get() = total > 0 && earned == total
}

/** Rules for what the Map and Medals screens list. Which landmarks a person may see is decided by the server. */
object Gallery {
    /**
     * Landmarks the server listed, in the server's order. One this app version has no artwork for (a landmark added
     * on the server later) is left out rather than shown without a medal.
     */
    fun entries(catalogue: Catalogue): List<MedalEntry> =
        catalogue.landmarks
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            .mapNotNull { server -> LandmarkCatalogue.byId(server.id)?.let { MedalEntry(it, server) } }

    fun progress(entries: List<MedalEntry>): Progress = Progress(entries.count { it.earned }, entries.size)

    /** The medal case holds only medals the person has collected, oldest first. */
    fun medalCase(entries: List<MedalEntry>): List<MedalEntry> =
        entries
            .filter { it.earned }
            .sortedWith(compareBy({ it.server.earnedAtMillis ?: Long.MAX_VALUE }, { it.server.sortOrder }))
}

/** A box on the map, in degrees. */
data class MapBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    val centerLatitude: Double get() = (south + north) / 2
    val centerLongitude: Double get() = (west + east) / 2
}

object MapView {
    /** Smallest box height or width shown, so a single landmark does not zoom in to street level. */
    const val MIN_SPAN_DEGREES = 0.02

    /** The box that holds every pin, widened to at least [MIN_SPAN_DEGREES] each way. Null when there are no pins. */
    fun boundsOf(points: List<Pair<Double, Double>>): MapBounds? {
        if (points.isEmpty()) return null
        var south = points.minOf { it.first }
        var north = points.maxOf { it.first }
        var west = points.minOf { it.second }
        var east = points.maxOf { it.second }
        if (north - south < MIN_SPAN_DEGREES) {
            val mid = (north + south) / 2
            south = mid - MIN_SPAN_DEGREES / 2
            north = mid + MIN_SPAN_DEGREES / 2
        }
        if (east - west < MIN_SPAN_DEGREES) {
            val mid = (east + west) / 2
            west = mid - MIN_SPAN_DEGREES / 2
            east = mid + MIN_SPAN_DEGREES / 2
        }
        return MapBounds(south, west, north, east)
    }
}

/** Links for "Directions" in the landmark details. */
object Directions {
    /** Opens whichever maps app the phone has. */
    fun geoUri(landmark: Landmark): String {
        val lat = coordinate(landmark.latitude)
        val lng = coordinate(landmark.longitude)
        val label = encode(landmark.name)
        return "geo:$lat,$lng?q=$lat,$lng($label)"
    }

    /** Used when no maps app is installed. */
    fun webUrl(landmark: Landmark): String =
        "https://www.google.com/maps/dir/?api=1&destination=${coordinate(landmark.latitude)}," +
            coordinate(landmark.longitude)

    private fun coordinate(value: Double) = String.format(Locale.US, "%.6f", value)

    private fun encode(text: String): String =
        java.net.URLEncoder
            .encode(text, "UTF-8")
            .replace("+", "%20")
}
