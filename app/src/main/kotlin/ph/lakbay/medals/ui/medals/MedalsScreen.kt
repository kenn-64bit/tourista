package ph.lakbay.medals.ui.medals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.lakbay.core.gallery.Gallery
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.MedalImage

private val TABS = listOf("Collection", "Medal case")

/** Medals (spec section 5): progress, then Collection (grid) and Medal case (one large medal, tap to flip). */
@Composable
fun MedalsScreen(entries: List<MedalEntry>) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var focusId by rememberSaveable { mutableStateOf<String?>(null) }
    val progress = Gallery.progress(entries)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Medals",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(progress.text, style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(
            progress = { if (progress.total == 0) 0f else progress.earned / progress.total.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryTabRow(selectedTabIndex = tab) {
            TABS.forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        if (tab == 0) {
            CollectionGrid(entries) { id ->
                focusId = id
                tab = 1
            }
        } else {
            MedalCase(Gallery.medalCase(entries), focusId)
        }
    }
}

@Composable
private fun CollectionGrid(
    entries: List<MedalEntry>,
    onOpen: (String) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(entries, key = { it.id }) { entry ->
            Column(
                Modifier.then(if (entry.earned) Modifier.clickable { onOpen(entry.id) } else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MedalImage(
                    entry.id,
                    Modifier.fillMaxWidth().aspectRatio(1f),
                    locked = entry.locked,
                    contentDescription = "${entry.landmark.name} medal, ${if (entry.earned) "collected" else "locked"}",
                    maxPx = 320,
                )
                Text(
                    entry.landmark.name,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    color =
                        if (entry.locked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                )
                if (!entry.server.open) {
                    // Only admins and people who already hold the medal ever see a landmark that is switched off.
                    Text("Closed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun MedalCase(
    medals: List<MedalEntry>,
    focusId: String?,
) {
    if (medals.isEmpty()) {
        Text(
            "No medals yet. Visit a landmark and scan its QR code to earn one.",
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            textAlign = TextAlign.Center,
        )
        return
    }
    val start = medals.indexOfFirst { it.id == focusId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { medals.size }
    LaunchedEffect(focusId) {
        val target = medals.indexOfFirst { it.id == focusId }
        if (target >= 0) pager.scrollToPage(target)
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { medals[it].id }) { page ->
            val entry = medals[page]
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                FlippableMedal(entry.id, entry.landmark.name, Modifier.fillMaxWidth().aspectRatio(1f))
                Text(
                    entry.landmark.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 16.dp),
                    textAlign = TextAlign.Center,
                )
                Text(entry.landmark.town, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("${pager.currentPage + 1} of ${medals.size}", modifier = Modifier.padding(8.dp))
    }
}
