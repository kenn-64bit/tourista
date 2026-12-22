package ph.lakbay.core.admin

import ph.lakbay.core.api.Catalogue

/** One landmark switch in the Manage landmarks screen. */
data class ManageRow(
    val id: String,
    val name: String,
    val town: String,
    /** The landmark's own switch. */
    val enabled: Boolean,
)

/** A region switch and the landmarks under it, in the order the server gave. */
data class ManageGroup(
    val regionId: String,
    val regionName: String,
    val regionEnabled: Boolean,
    val rows: List<ManageRow>,
)

/** Builds the admin list from the catalogue. Switch values the server did not send (non-admins) count as off. */
object ManageList {
    fun groups(catalogue: Catalogue): List<ManageGroup> =
        catalogue.regions.map { region ->
            ManageGroup(
                regionId = region.id,
                regionName = region.name,
                regionEnabled = region.enabled == true,
                rows =
                    catalogue.landmarks
                        .filter { it.regionId == region.id }
                        .sortedBy { it.sortOrder }
                        .map { ManageRow(it.id, it.name, it.town, it.enabled == true) },
            )
        }

    /** True when a visitor can actually reach the landmark: both its switch and its region's switch are on. */
    fun isLive(
        group: ManageGroup,
        row: ManageRow,
    ): Boolean = group.regionEnabled && row.enabled
}
