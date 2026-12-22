package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Compares the catalogue with LAKBAY_FINAL.md itself, so a transcription error cannot hide in a second copy.
 * Reads sections 3 (landmark table and descriptions) and 4 (shape and field colour table).
 */
class LandmarkSpecDocumentTest {
    private val spec: String = File("../LAKBAY_FINAL.md").readText()

    private val landmarkRows =
        Regex("""^\| (\d+) \| `([\w-]+)` \| (.+?) \| (.+?) \| ([\d.]+), ([\d.]+) \| (\d+) \|$""", RegexOption.MULTILINE)
            .findAll(spec)
            .toList()

    private val medalRows =
        Regex("""^\| (\d+) \| `([\w-]+)` \| (Hexagon|Round) \| .*?`(#[0-9A-F]{6})` \|""", RegexOption.MULTILINE)
            .findAll(spec)
            .toList()

    private val descriptionBlock: String =
        spec.substringAfter("### Descriptions shown in the app").substringBefore("### On/off rules")

    private val descriptions =
        Regex("""^(\d+)\. \*\*(.+?):\*\* (.+)$""", RegexOption.MULTILINE)
            .findAll(descriptionBlock)
            .associate { it.groupValues[1].toInt() to it.groupValues[3] }

    @Test
    fun specHasTenOfEachTableRow() {
        assertEquals(10, landmarkRows.size)
        assertEquals(10, medalRows.size)
        assertEquals(10, descriptions.size)
    }

    @Test
    fun landmarkTableMatchesTheCatalogueExactly() {
        landmarkRows.forEach { m ->
            val (number, id, name, town, lat, lng, radius) = m.destructured
            val landmark = LandmarkCatalogue.landmarks[number.toInt() - 1]
            assertEquals(id, landmark.id)
            assertEquals(name, landmark.name)
            assertEquals(town, landmark.town)
            assertEquals(lat.toDouble(), landmark.latitude, 0.0)
            assertEquals(lng.toDouble(), landmark.longitude, 0.0)
            assertEquals(radius.toInt(), landmark.radiusMetres)
        }
    }

    @Test
    fun shapeAndFieldColourTableMatchesTheCatalogue() {
        medalRows.forEach { m ->
            val (number, id, shape, colour) = m.destructured
            val landmark = LandmarkCatalogue.landmarks[number.toInt() - 1]
            assertEquals(id, landmark.id)
            assertEquals(shape.uppercase(), landmark.shape.name)
            assertEquals(colour, landmark.fieldColorHex)
        }
    }

    @Test
    fun descriptionsMatchTheSpecWordForWord() {
        LandmarkCatalogue.landmarks.forEach {
            assertEquals("description of ${it.id}", descriptions[it.number], it.description)
        }
    }

    @Test
    fun specTextIsAvailableToTheTest() {
        assertTrue(spec.contains("## 3. Landmarks (Cavite)"))
    }
}
