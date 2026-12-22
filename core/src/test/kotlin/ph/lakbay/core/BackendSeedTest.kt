package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The landmark rows the server is seeded with must match the catalogue the apps ship with. */
class BackendSeedTest {
    private val seed: String = File("../backend/migrations/0003_seed_cavite.sql").readText()

    /** Splits a SQL values row such as `('a', 'b''c', 1.5, 3)` into its fields, undoing doubled quotes. */
    private fun fields(row: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote = false
        var i = 0
        while (i < row.length) {
            val ch = row[i]
            when {
                inQuote && ch == '\'' && i + 1 < row.length && row[i + 1] == '\'' -> {
                    cur.append('\'')
                    i++
                }

                ch == '\'' -> {
                    inQuote = !inQuote
                }

                !inQuote && ch == ',' -> {
                    out += cur.toString().trim()
                    cur.clear()
                }

                else -> {
                    cur.append(ch)
                }
            }
            i++
        }
        out += cur.toString().trim()
        return out
    }

    private val rows: List<List<String>> =
        seed
            .substringAfter("sort_order)\nvalues\n")
            .substringBefore("\non conflict")
            .lines()
            .filter { it.isNotBlank() }
            .map {
                fields(
                    it
                        .trim()
                        .removeSuffix(",")
                        .removePrefix("(")
                        .removeSuffix(")"),
                )
            }

    @Test
    fun seedHasTenRowsInCatalogueOrder() {
        assertEquals(10, rows.size)
        assertEquals(LandmarkCatalogue.landmarks.map { it.id }, rows.map { it[0] })
    }

    @Test
    fun everySeedFieldMatchesTheCatalogue() {
        rows.zip(LandmarkCatalogue.landmarks).forEach { (f, l) ->
            assertEquals(l.id, f[0])
            assertEquals(l.regionId, f[1])
            assertEquals(l.name, f[2])
            assertEquals(l.town, f[3])
            assertEquals(l.description, f[4])
            assertEquals(l.latitude, f[5].toDouble(), 0.0)
            assertEquals(l.longitude, f[6].toDouble(), 0.0)
            assertEquals(l.radiusMetres, f[7].toInt())
            assertEquals(l.number, f[8].toInt())
        }
    }

    @Test
    fun theRegionRowIsCavite() {
        assertEquals(true, seed.contains("values ('cavite', 'Cavite', true)"))
        assertEquals(LandmarkCatalogue.regions.map { it.id }, listOf("cavite"))
    }
}
