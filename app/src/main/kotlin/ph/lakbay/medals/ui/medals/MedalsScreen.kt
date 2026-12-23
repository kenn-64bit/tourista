package ph.lakbay.medals.ui.medals

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ph.lakbay.core.MedalShape
import ph.lakbay.core.gallery.Gallery
import ph.lakbay.core.gallery.LandmarkSearch
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LocalLeaving
import ph.lakbay.medals.ui.components.ProgressMarkers
import ph.lakbay.medals.ui.components.TabTransition
import ph.lakbay.medals.ui.components.focusRing
import ph.lakbay.medals.ui.components.hexagonPath
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Motion
import ph.lakbay.medals.ui.theme.Space
import java.time.ZoneId

private val TABS = listOf("Collection", "Medal case")

/** A medal's image is square with a thin clear margin, so its box is a little larger than the design's medal. */
private const val GRID_MEDAL = 137
private const val SMALL_MEDAL = 107
private const val CASE_MEDAL = 109
private const val LARGE_TEXT = 1.5f
private const val CLOSED_ALPHA = 0.55f

private const val DESIGN_WIDTH = 390f
private val SLOT_ACROSS = listOf(79, 195, 311, 137, 253, 79, 195, 311, 137, 253)
private val SLOT_ROW = listOf(0, 0, 0, 1, 1, 2, 2, 2, 3, 3)

/** Medals (design section 8.4): the count and markers, then the collection grid or the medal case. */
@Composable
fun MedalsScreen(
    entries: List<MedalEntry>,
    tab: Int,
    onTab: (Int) -> Unit,
    onOpen: (String) -> Unit,
    onOpenMap: () -> Unit,
) {
    val progress = Gallery.progress(entries)
    val ordered = LandmarkSearch.caseOrder(entries)

    Column(Modifier.fillMaxSize()) {
        MedalsBack(onOpenMap)
        MedalsHeader(progress.text)
        ProgressMarkers(
            ordered.map { it.landmark.shape },
            progress.earned,
            Modifier.padding(start = Space.xl, end = 28.dp, top = 10.dp),
        )
        Tabs(tab, onTab)
        TabTransition(tab, order = { it }) { shown ->
            if (shown == 0) {
                CollectionGrid(entries, ordered, onOpen, onOpenMap)
            } else {
                MedalCase(ordered, onOpen, onOpenMap)
            }
        }
    }
}

/** The chevron back to the map, which the system Back does too. */
@Composable
internal fun MedalsBack(onBack: () -> Unit) {
    BackHandler(!LocalLeaving.current, onBack)
    IconAction("back", "Back to map", onBack, Modifier.padding(start = Space.m, top = Space.xs))
}

/** The title and the count. At large text sizes the count goes under the title, so neither is broken in two. */
@Composable
internal fun MedalsHeader(count: String) {
    val padded = Modifier.fillMaxWidth().padding(start = Space.xxl, end = Space.xxl, top = Space.s)
    val color = LakbayTheme.colors.textPrimary
    if (LocalDensity.current.fontScale >= LARGE_TEXT) {
        Column(padded) {
            Heading("Medals")
            Text(count, style = LakbayType.label, color = color)
        }
    } else {
        Row(padded) {
            Heading("Medals", Modifier.weight(1f).padding(end = Space.m).alignByBaseline())
            Text(count, Modifier.alignByBaseline(), style = LakbayType.label, color = color)
        }
    }
}

@Composable
internal fun Tabs(
    active: Int,
    onTab: (Int) -> Unit,
) {
    val colors = LakbayTheme.colors
    val still = reducedMotion()
    val at by animateFloatAsState(
        active.toFloat(),
        if (still) snap() else tween(Motion.TAB_MS, easing = Motion.smooth),
        label = "underline",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Space.xxl, end = Space.xxl, top = 10.dp)
            .drawWithContent {
                drawContent()
                val line = 3.dp.toPx()
                val width = size.width / TABS.size
                drawRect(colors.tabIndicator, Offset(width * at, size.height - line), Size(width, line))
            },
    ) {
        TABS.forEachIndexed { index, title ->
            val on = index == active
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .focusRing()
                    .clickable(role = Role.Tab) { onTab(index) }
                    .semantics { selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    title,
                    style = if (on) LakbayType.label.copy(fontWeight = FontWeight.Bold) else LakbayType.label,
                    color = if (on) colors.textPrimary else colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun CollectionGrid(
    entries: List<MedalEntry>,
    ordered: List<MedalEntry>,
    onOpen: (String) -> Unit,
    onOpenMap: () -> Unit,
) {
    // At the largest text sizes two columns are too narrow for the names.
    val wide = LocalDensity.current.fontScale >= LARGE_TEXT
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (wide) 1 else 2),
        contentPadding = PaddingValues(start = Space.xl, end = Space.xl, top = 24.dp, bottom = Space.xl),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (entries.none { it.earned }) {
            item(span = { GridItemSpan(maxLineSpan) }) { FirstMedalCard(onOpenMap) }
        }
        items(ordered, key = { it.id }) { entry ->
            if (wide) WideCell(entry, onOpen) else Cell(entry, onOpen)
        }
    }
}

private fun spoken(entry: MedalEntry) = "${entry.landmark.name} medal, ${if (entry.earned) "collected" else "locked"}"

@Composable
private fun Modifier.opens(
    entry: MedalEntry,
    onOpen: (String) -> Unit,
) = if (entry.earned) focusRing().clickable(role = Role.Button) { onOpen(entry.id) } else this

@Composable
private fun Picture(
    entry: MedalEntry,
    size: Int,
) {
    MedalImage(
        entry.id,
        Modifier.size(size.dp).alpha(if (entry.server.open) 1f else CLOSED_ALPHA),
        locked = entry.locked,
        contentDescription = spoken(entry),
        maxPx = 400,
    )
}

@Composable
private fun Status(entry: MedalEntry) {
    val colors = LakbayTheme.colors
    val at = entry.server.earnedAtMillis
    val text =
        when {
            !entry.server.open -> "Closed for now"
            at != null -> "Collected ${LandmarkSearch.shortDate(at, ZoneId.systemDefault())}"
            entry.earned -> "Collected"
            else -> "Not collected yet"
        }
    val color = if (entry.earned) colors.textLink else colors.textSecondary
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
        if (entry.earned) Icon("check", color, size = 16.dp)
        Text(text, style = LakbayType.caption, color = color)
    }
}

@Composable
private fun Name(
    entry: MedalEntry,
    align: TextAlign,
) {
    Text(
        entry.landmark.name,
        style = LakbayType.label.copy(fontWeight = FontWeight.Bold, lineHeight = 21.sp),
        color = LakbayTheme.colors.textPrimary,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Cell(
    entry: MedalEntry,
    onOpen: (String) -> Unit,
) {
    Column(
        Modifier.heightIn(min = 212.dp).opens(entry, onOpen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Picture(entry, GRID_MEDAL)
        Box(Modifier.padding(top = 6.dp, bottom = 2.dp)) { Name(entry, TextAlign.Center) }
        Status(entry)
    }
}

@Composable
private fun WideCell(
    entry: MedalEntry,
    onOpen: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().opens(entry, onOpen),
        horizontalArrangement = Arrangement.spacedBy(Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Picture(entry, SMALL_MEDAL)
        Column(Modifier.weight(1f)) {
            Name(entry, TextAlign.Start)
            Status(entry)
        }
    }
}

/** Shown above the grid until the first medal is collected. */
@Composable
private fun FirstMedalCard(onOpenMap: () -> Unit) {
    val colors = LakbayTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceCard, RoundedCornerShape(Corners.card))
            .padding(Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Heading("Earn your first medal", style = LakbayType.titleMd.copy(color = colors.textOnCard))
        val steps =
            listOf("Pick a landmark on the map", "Go there and find the Lakbay marker", "Scan its QR code")
        steps.forEachIndexed { index, step ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Text(
                    "${index + 1}",
                    Modifier.widthIn(min = 36.dp),
                    style = LakbayType.titleXl.copy(fontSize = 30.sp),
                    color = if (colors.isDark) colors.accent else colors.textOnCard,
                    textAlign = TextAlign.Center,
                )
                Text(step, style = LakbayType.body, color = colors.textOnCard)
            }
        }
        LakbayButton("Open map", onOpenMap, Modifier.fillMaxWidth())
    }
}

/** Slots in rows of 3, 2, 3, 2. A collected medal fills its slot and opens its page. */
@Composable
private fun MedalCase(
    ordered: List<MedalEntry>,
    onOpen: (String) -> Unit,
    onOpenMap: () -> Unit,
) {
    val empty = ordered.none { it.earned }
    val apart = if (empty) 85 else 108
    val circle = if (empty) 84 else 106
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 30.dp, bottom = Space.xl),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height((apart * 3 + circle + 1).dp)) {
            val scale = (maxWidth.value / DESIGN_WIDTH).coerceAtMost(1f)
            val left = (maxWidth.value - DESIGN_WIDTH * scale) / 2
            ordered.take(SLOT_ACROSS.size).forEachIndexed { index, entry ->
                val across = left + SLOT_ACROSS[index] * scale
                val down = SLOT_ROW[index] * apart + circle / 2f
                if (entry.earned) {
                    val side = CASE_MEDAL * scale
                    MedalImage(
                        entry.id,
                        Modifier
                            .offset((across - side / 2).dp, (down - side / 2).dp)
                            .size(side.dp)
                            .opens(entry, onOpen),
                        contentDescription = spoken(entry),
                        maxPx = 320,
                        rim = 3.dp,
                    )
                } else {
                    val round = entry.landmark.shape == MedalShape.ROUND
                    val width = (if (round) circle.toFloat() else circle * 96f / 106f) * scale
                    val height = (if (round) circle.toFloat() else circle * 107f / 106f) * scale
                    EmptySlot(
                        round,
                        Modifier
                            .offset((across - width / 2).dp, (down - height / 2).dp)
                            .size(width.dp, height.dp)
                            .semantics { contentDescription = "${entry.landmark.name} medal, not collected yet" },
                    )
                }
            }
        }
        if (empty) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Heading("Your case is empty", style = LakbayType.titleMd, align = TextAlign.Center)
                Text(
                    "Scan the QR code at a landmark and its medal lands here.",
                    style = LakbayType.body,
                    color = LakbayTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                LakbayButton("Open map", onOpenMap, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EmptySlot(
    round: Boolean,
    modifier: Modifier,
) {
    val colors = LakbayTheme.colors
    val shape: Shape? = if (round) CircleShape else null
    Box(
        modifier.drawBehind {
            val line = Stroke(2.dp.toPx())
            if (shape != null) {
                drawCircle(colors.slotEmpty)
                drawCircle(colors.slotLine, size.minDimension / 2 - line.width / 2, style = line)
            } else {
                val path = hexagonPath(size)
                drawPath(path, colors.slotEmpty)
                drawPath(path, colors.slotLine, style = line)
            }
        },
    )
}
