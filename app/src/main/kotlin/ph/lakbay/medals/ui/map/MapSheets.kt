package ph.lakbay.medals.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ph.lakbay.core.gallery.LandmarkSearch
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.focusRing
import ph.lakbay.medals.ui.components.raised
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space
import java.time.ZoneId

private const val CLOSED_ALPHA = 0.55f

/** "Cavite City", with what the person or the landmark's state adds to it. */
private fun townLine(entry: MedalEntry): String {
    val at = entry.server.earnedAtMillis
    val town = entry.landmark.town
    return when {
        !entry.server.open -> "$town. Closed for now"
        entry.earned && at != null -> "$town, collected ${LandmarkSearch.shortDate(at, ZoneId.systemDefault())}"
        entry.earned -> "$town, collected"
        else -> town
    }
}

private fun Modifier.closedLook(entry: MedalEntry) = if (entry.server.open) this else alpha(CLOSED_ALPHA)

/** The box at the top of the map that opens the search. */
@Composable
fun SearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .focusRing()
            .background(colors.surfaceControl, RoundedCornerShape(Corners.control))
            .border(1.dp, colors.borderControl, RoundedCornerShape(Corners.control))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon("search", colors.textPrimary, size = 22.dp)
        Text("Search landmarks", style = LakbayType.body, color = colors.textSecondary)
    }
}

/** The search box while searching, with its close and clear buttons. */
@Composable
fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(colors.surfaceControl, RoundedCornerShape(Corners.control))
            .border(1.dp, colors.borderControl, RoundedCornerShape(Corners.control))
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction("back", "Close search", onClose)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = LakbayType.body.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.textPrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { manager.clearFocus() }),
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
                    .focusRequester(focus)
                    .semantics { contentDescription = "Search by name or town" },
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text("Search by name or town", style = LakbayType.body, color = colors.textSecondary)
                }
                inner()
            },
        )
        if (query.isNotEmpty()) IconAction("close", "Clear search", { onChange("") })
    }
}

/** A medal, a name and one line under it: a search result or one landmark of a group. */
@Composable
private fun LandmarkRow(
    entry: MedalEntry,
    medal: Int,
    line: String,
    trailing: String?,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val colors = LakbayTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (divider) 76.dp else 60.dp)
                .focusRing()
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MedalImage(entry.id, Modifier.size(medal.dp).closedLook(entry), locked = entry.locked, maxPx = 160)
            Column(Modifier.weight(1f).padding(vertical = Space.s)) {
                Text(
                    entry.landmark.name,
                    style = LakbayType.label.copy(lineHeight = 21.sp),
                    color = colors.textPrimary,
                )
                Text(line, style = LakbayType.caption, color = colors.textSecondary)
            }
            if (trailing != null) Icon(trailing, colors.textSecondary, size = 20.dp)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
    }
}

/** The sheet for the selected landmark. */
@Composable
fun LandmarkSheetContent(
    entry: MedalEntry,
    onScan: (() -> Unit)?,
    online: Boolean,
    onDirections: () -> Unit,
) {
    val colors = LakbayTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        MedalImage(
            entry.id,
            Modifier.size(width = 83.dp, height = 93.dp).closedLook(entry),
            locked = entry.locked,
            maxPx = 256,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading(entry.landmark.name, style = LakbayType.titleMd.copy(fontSize = 22.sp, lineHeight = 27.sp))
            Text(townLine(entry), style = LakbayType.bodySmall, color = colors.textSecondary)
        }
    }
    Text(
        entry.landmark.description,
        Modifier.padding(top = 16.dp),
        style = LakbayType.bodySmall,
        color = colors.textPrimary,
    )
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onScan !=
            null
        ) {
            LakbayButton("Scan QR code", onScan, Modifier.weight(181f), ready = online, icon = "scan-qr")
        }
        LakbayButton("Directions", onDirections, Modifier.weight(159f), kind = ButtonKind.SECOND, ready = online)
    }
    if (!online) {
        Text(
            "Scanning and directions need a connection.",
            Modifier.padding(top = 12.dp),
            style = LakbayType.bodySmall,
            color = colors.textSecondary,
        )
    }
}

/** The sheet for pins that sit too close together to tap apart. */
@Composable
fun ColumnScope.GroupSheetContent(
    entries: List<MedalEntry>,
    onPick: (MedalEntry) -> Unit,
) {
    Heading(
        "${entries.size} landmarks close together",
        Modifier.padding(bottom = 6.dp),
        style = LakbayType.titleMd.copy(fontSize = 22.sp, lineHeight = 27.sp),
    )
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        for (entry in LandmarkSearch.ordered(entries)) {
            val at = entry.server.earnedAtMillis
            val line =
                when {
                    !entry.server.open -> "Closed for now"
                    at != null -> "Collected ${LandmarkSearch.shortDate(at, ZoneId.systemDefault())}"
                    entry.earned -> "Collected"
                    else -> "Not collected yet"
                }
            LandmarkRow(entry, 52, line, "chevron-right", divider = false) { onPick(entry) }
        }
    }
}

/** The sheet of the search: every landmark, the matches, or the no-match message. */
@Composable
fun SearchSheetContent(
    all: List<MedalEntry>,
    query: String,
    onPick: (MedalEntry) -> Unit,
    onShowAll: () -> Unit,
) {
    val colors = LakbayTheme.colors
    val found = LandmarkSearch.matches(all, query)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Heading(
            LandmarkSearch.heading(query, found.size),
            Modifier.padding(bottom = 10.dp),
            style = if (found.isEmpty()) LakbayType.titleMd else LakbayType.titleSm,
        )
        if (found.isEmpty()) {
            Text(
                "Check the spelling, or look through the ${all.size} landmarks that have medals.",
                style = LakbayType.body,
                color = colors.textSecondary,
            )
            LakbayButton("Show all ${all.size} landmarks", onShowAll, Modifier.fillMaxWidth().padding(top = 16.dp))
            LakbayButton(
                "Clear search",
                onShowAll,
                Modifier.fillMaxWidth().padding(top = 16.dp),
                kind = ButtonKind.SECOND,
            )
        }
        for (entry in found) {
            val check = if (entry.earned) "check" else null
            LandmarkRow(entry, 56, townLine(entry), check, divider = true) { onPick(entry) }
        }
    }
}

/** Zoom out, zoom in and credits, in one raised box. */
@Composable
fun MapControls(
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onCredits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paint = LakbayTheme.colors.buttonNeutral
    Row(modifier.raised(paint).padding(1.dp)) {
        IconAction("zoom-out", "Zoom out", onZoomOut, color = paint.text)
        IconAction("zoom-in", "Zoom in", onZoomIn, color = paint.text)
        IconAction("info", "Map credits", onCredits, color = paint.text)
    }
}
