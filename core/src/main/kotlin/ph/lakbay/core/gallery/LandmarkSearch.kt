package ph.lakbay.core.gallery

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How the Map search and the lists order and describe landmarks. */
object LandmarkSearch {
    /** Collected medals first, then by landmark number. */
    fun ordered(entries: List<MedalEntry>): List<MedalEntry> =
        entries.sortedWith(compareBy({ !it.earned }, { it.landmark.number }))

    /** Landmarks whose name or town contains [query], ignoring case and the kind of apostrophe. */
    fun matches(
        entries: List<MedalEntry>,
        query: String,
    ): List<MedalEntry> {
        val wanted = plain(query)
        return ordered(entries).filter { wanted in plain(it.landmark.name) || wanted in plain(it.landmark.town) }
    }

    fun heading(
        query: String,
        found: Int,
    ): String {
        val typed = query.trim()
        return when {
            typed.isEmpty() -> "$found landmarks"
            found == 0 -> "No match for “$typed”"
            found == 1 -> "1 match for “$typed”"
            else -> "$found matches for “$typed”"
        }
    }

    /** "Dec 6", in the phone's time zone. */
    fun shortDate(
        millis: Long,
        zone: ZoneId,
    ): String = DateTimeFormatter.ofPattern("MMM d", Locale.US).format(Instant.ofEpochMilli(millis).atZone(zone))

    /** "December 6, 2026", in the phone's time zone. */
    fun longDate(
        millis: Long,
        zone: ZoneId,
    ): String = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US).format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Collected medals oldest first, then the rest by landmark number: the order of the markers and the case. */
    fun caseOrder(entries: List<MedalEntry>): List<MedalEntry> =
        Gallery.medalCase(entries) + entries.filterNot { it.earned }.sortedBy { it.landmark.number }

    private fun plain(text: String) = text.trim().lowercase(Locale.ROOT).replace('’', '\'')
}
