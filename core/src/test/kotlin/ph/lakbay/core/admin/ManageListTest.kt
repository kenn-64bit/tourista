package ph.lakbay.core.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.CatalogueLandmark
import ph.lakbay.core.api.CatalogueRegion

class ManageListTest {
    private fun landmark(
        id: String,
        region: String,
        order: Int,
        enabled: Boolean?,
    ) = CatalogueLandmark(
        id = id,
        regionId = region,
        name = "Name $id",
        town = "Town",
        description = "",
        latitude = 14.0,
        longitude = 120.0,
        radiusMetres = 100,
        sortOrder = order,
        open = true,
        earned = false,
        earnedAtMillis = null,
        enabled = enabled,
        regionEnabled = null,
    )

    private val catalogue =
        Catalogue(
            regions = listOf(CatalogueRegion("cavite", "Cavite", true), CatalogueRegion("laguna", "Laguna", false)),
            landmarks =
                listOf(
                    landmark("b", "cavite", 2, false),
                    landmark("a", "cavite", 1, true),
                    landmark("c", "laguna", 1, true),
                    landmark("d", "cavite", 3, null),
                ),
        )

    @Test
    fun `landmarks are grouped under their region and ordered by sort order`() {
        val groups = ManageList.groups(catalogue)
        assertEquals(listOf("cavite", "laguna"), groups.map { it.regionId })
        assertEquals(listOf("a", "b", "d"), groups[0].rows.map { it.id })
        assertEquals(listOf("c"), groups[1].rows.map { it.id })
    }

    @Test
    fun `a switch the server did not send counts as off`() {
        val rows = ManageList.groups(catalogue)[0].rows
        assertFalse(rows.first { it.id == "d" }.enabled)
    }

    @Test
    fun `a landmark is live only when its own switch and its region switch are both on`() {
        val (cavite, laguna) = ManageList.groups(catalogue)
        assertTrue(ManageList.isLive(cavite, cavite.rows.first { it.id == "a" }))
        assertFalse(ManageList.isLive(cavite, cavite.rows.first { it.id == "b" }))
        assertFalse(ManageList.isLive(laguna, laguna.rows.first { it.id == "c" }))
    }
}
