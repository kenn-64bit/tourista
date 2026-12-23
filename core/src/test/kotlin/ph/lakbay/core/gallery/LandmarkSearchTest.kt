package ph.lakbay.core.gallery

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.CatalogueLandmark
import java.time.ZoneOffset

class LandmarkSearchTest {
    private fun entry(
        index: Int,
        earned: Boolean,
    ): MedalEntry {
        val mark = LandmarkCatalogue.landmarks[index]
        return MedalEntry(
            mark,
            CatalogueLandmark(
                id = mark.id,
                regionId = mark.regionId,
                name = mark.name,
                town = mark.town,
                description = mark.description,
                latitude = mark.latitude,
                longitude = mark.longitude,
                radiusMetres = mark.radiusMetres,
                sortOrder = mark.number,
                open = true,
                earned = earned,
                earnedAtMillis = null,
                enabled = null,
                regionEnabled = null,
            ),
        )
    }

    private val all = LandmarkCatalogue.landmarks.indices.map { entry(it, earned = it == 3) }

    @Test
    fun collectedComeFirstThenByNumber() {
        assertEquals(
            listOf(4, 1, 2, 3, 5),
            LandmarkSearch.ordered(all).take(5).map { it.landmark.number },
        )
    }

    @Test
    fun matchesNameOrTownWithoutCareForCaseOrApostrophe() {
        assertEquals(listOf(4, 2, 5), LandmarkSearch.matches(all, " tagaytay ").map { it.landmark.number })
        assertEquals(listOf(5), LandmarkSearch.matches(all, "people’s").map { it.landmark.number })
        assertEquals(emptyList<MedalEntry>(), LandmarkSearch.matches(all, "Rizal Shrine"))
    }

    @Test
    fun headingCountsWhatWasFound() {
        assertEquals("10 landmarks", LandmarkSearch.heading("", 10))
        assertEquals("1 match for “Kawit”", LandmarkSearch.heading("Kawit", 1))
        assertEquals("3 matches for “Tagaytay”", LandmarkSearch.heading("Tagaytay ", 3))
        assertEquals("No match for “x”", LandmarkSearch.heading("x", 0))
    }

    @Test
    fun shortDateIsMonthAndDay() {
        assertEquals("Jan 2", LandmarkSearch.shortDate(86_400_000L, ZoneOffset.UTC))
    }
}
