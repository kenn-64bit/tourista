package ph.lakbay.medals.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import ph.lakbay.core.gallery.Directions
import ph.lakbay.core.gallery.LandmarkSearch
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.LakbayDialog
import ph.lakbay.medals.ui.components.SheetSurface
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.components.sheetChange
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

private const val SEARCH_SHEET_DP = 412
private const val SEARCH_BAR_ROOM_DP = 76

// The sheet's padding and heading row, which the list does not get.
private const val SEARCH_HEADER_DP = 96

private enum class SheetKind { SEARCH, GROUP, LANDMARK, NONE }

/** What the bottom sheet shows. A leaving sheet keeps its own. */
private data class Sheet(
    val kind: SheetKind,
    val selected: MedalEntry? = null,
    val grouped: List<MedalEntry> = emptyList(),
)

/** What the Map tab remembers while another tab or the scanner is open. */
@Stable
class MapMemory(
    selected: String? = null,
    searching: Boolean = false,
    query: String = "",
    camera: List<Double> = emptyList(),
) {
    /** Null until something has been chosen, "" when the person closed the sheet. */
    var selectedId by mutableStateOf(selected)
    var searching by mutableStateOf(searching)
    var query by mutableStateOf(query)
    var group by mutableStateOf<PinGroup?>(null)
    val handle = MapHandle().also { it.camera = camera }

    companion object {
        val Saver: Saver<MapMemory, Any> =
            listSaver(
                save = { listOf(it.selectedId, it.searching, it.query, ArrayList(it.handle.camera)) },
                restore = {
                    @Suppress("UNCHECKED_CAST") // The list saved just above holds exactly this.
                    val camera = it[3] as List<Double>
                    MapMemory(it[0] as String?, it[1] as Boolean, it[2] as String, camera)
                },
            )
    }
}

/**
 * The Map tab (design section 8.2). Every landmark is a pin; the sheet shows the selected one. [onScan] is null
 * until the scanner can be opened.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    entries: List<MedalEntry>,
    memory: MapMemory,
    onScan: ((MedalEntry) -> Unit)?,
    online: Boolean = true,
    savedMap: String? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    var credits by remember { mutableStateOf(false) }
    val still = reducedMotion()
    // A sheet can be put away, so the map can be seen. Choosing something brings it back.
    var hidden by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val first = LandmarkSearch.ordered(entries).firstOrNull { !it.earned }
    val selected = entries.firstOrNull { it.id == (memory.selectedId ?: first?.id) }
    val grouped =
        memory.group
            ?.ids
            ?.mapNotNull { id -> entries.firstOrNull { it.id == id } }
            .orEmpty()

    fun pick(entry: MedalEntry) {
        memory.selectedId = entry.id
        memory.group = null
        memory.searching = false
        hidden = false
        memory.handle.show(entry)
    }

    fun closeSearch() {
        memory.searching = false
        memory.query = ""
        hidden = false
    }

    fun toggle() {
        focus.clearFocus()
        hidden = !hidden
    }

    BackHandler(memory.searching) { closeSearch() }
    BackHandler(!memory.searching && memory.group != null) { memory.group = null }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        LandmarkMap(
            entries,
            selected?.id,
            memory.group,
            memory.handle,
            onTap = { id ->
                if (memory.searching) closeSearch()
                memory.selectedId = id ?: ""
                hidden = false
            },
            onGroup = {
                memory.group = it
                if (it != null) hidden = false
            },
            modifier = Modifier.fillMaxSize(),
        )

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            // With the keyboard up there is no room for them under the search box.
            if (!(memory.searching && WindowInsets.isImeVisible)) {
                MapControls(
                    onZoomOut = memory.handle::zoomOut,
                    onZoomIn = memory.handle::zoomIn,
                    onCredits = { credits = true },
                    bearing = memory.handle.bearing,
                    onRecenter = { memory.handle.recenter(entries, density) },
                    modifier = Modifier.align(Alignment.End).padding(end = Space.l, bottom = Space.l),
                )
            }
            val sheet =
                when {
                    memory.searching -> Sheet(SheetKind.SEARCH)
                    grouped.isNotEmpty() -> Sheet(SheetKind.GROUP, grouped = grouped)
                    selected != null -> Sheet(SheetKind.LANDMARK, selected)
                    else -> Sheet(SheetKind.NONE)
                }
            AnimatedContent(
                targetState = sheet,
                modifier = Modifier.fillMaxWidth(),
                contentKey = { it.kind },
                contentAlignment = Alignment.BottomCenter,
                transitionSpec = { sheetChange(still) },
                label = "sheet",
            ) { shown ->
                when (shown.kind) {
                    SheetKind.SEARCH -> {
                        val height = minOf(SEARCH_SHEET_DP.dp, room - (SEARCH_BAR_ROOM_DP + SEARCH_BAR_ROOM_DP).dp)
                        val list = height.coerceAtLeast(120.dp) - SEARCH_HEADER_DP.dp
                        SheetSurface(top = 18.dp) {
                            val clear = { memory.query = "" }
                            SearchSheetContent(entries, memory.query, ::pick, clear, hidden, ::toggle, list)
                        }
                    }

                    SheetKind.GROUP -> {
                        SheetSurface(Modifier.heightIn(max = room / 2), top = 24.dp) {
                            GroupSheetContent(shown.grouped, ::pick, hidden, ::toggle)
                        }
                    }

                    SheetKind.LANDMARK -> {
                        val entry = shown.selected ?: return@AnimatedContent
                        SheetSurface(Modifier.heightIn(max = room * 0.6f), top = 20.dp) {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                LandmarkSheetContent(
                                    entry,
                                    onScan?.let { scan -> { scan(entry) } },
                                    online,
                                    { openDirections(context, entry) },
                                    hidden,
                                    ::toggle,
                                )
                            }
                        }
                    }

                    SheetKind.NONE -> {
                        Spacer(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        val top = Modifier.statusBarsPadding().padding(start = Space.l, end = Space.l, top = Space.s)
        if (memory.searching) {
            SearchField(memory.query, {
                memory.query = it
                hidden = false
            }, ::closeSearch, top)
        } else {
            Column(top, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchButton({ memory.searching = true })
                if (!online) OfflineBanner(savedMap)
            }
        }
    }

    if (credits) {
        LakbayDialog(onClose = { credits = false }) {
            Heading("Map credits", style = LakbayType.titleMd)
            Text(
                "Map by OpenFreeMap, © OpenMapTiles, data from OpenStreetMap.",
                Modifier.padding(top = Space.m, bottom = Space.l),
                style = LakbayType.body,
                color = LakbayTheme.colors.textPrimary,
                lineHeight = LakbayType.body.lineHeight,
            )
        }
    }
}

/** Opens a maps app, or the web page when the phone has none. */
internal fun openDirections(
    context: Context,
    entry: MedalEntry,
) {
    for (link in listOf(Directions.geoUri(entry.landmark), Directions.webUrl(entry.landmark))) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // No app handles this kind of link: try the next one.
        }
    }
}
