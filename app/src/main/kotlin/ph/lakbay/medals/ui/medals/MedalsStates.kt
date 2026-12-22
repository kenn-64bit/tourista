package ph.lakbay.medals.ui.medals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.HexagonShape
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.ProgressMarkers
import ph.lakbay.medals.ui.components.Skeleton
import ph.lakbay.medals.ui.components.SvgArt
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

/** Which of the six loading shapes are hexagons, row by row. */
private val LOADING_HEXAGONS = listOf(true, false, true, false, false, true)

/** The Medals screen while the list is on its way. */
@Composable
fun MedalsLoading(
    tab: Int,
    onTab: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = Space.xxl, end = Space.xxl, top = Space.s)) {
            Heading("Medals", Modifier.weight(1f).alignByBaseline())
            Text(
                "Loading medals",
                Modifier.alignByBaseline(),
                style = LakbayType.label,
                color = LakbayTheme.colors.textPrimary,
            )
        }
        ProgressMarkers(
            LandmarkCatalogue.landmarks.map { it.shape },
            earned = 0,
            Modifier.padding(start = Space.xl, end = 28.dp, top = 10.dp),
        )
        Tabs(tab, onTab)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            for (row in LOADING_HEXAGONS.chunked(2)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Space.xl)) {
                    for (hexagon in row) SkeletonCell(hexagon, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SkeletonCell(
    hexagon: Boolean,
    modifier: Modifier,
) {
    Column(modifier.height(212.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            if (hexagon) {
                Skeleton(Modifier.size(width = 121.dp, height = 134.dp), HexagonShape)
            } else {
                Skeleton(Modifier.size(134.dp), CircleShape)
            }
            Box(Modifier.size(94.dp).background(LakbayTheme.colors.background.copy(alpha = 0.6f), CircleShape))
        }
        Skeleton(Modifier.padding(top = 10.dp).size(width = 131.dp, height = 16.dp))
        Skeleton(Modifier.padding(top = 10.dp).size(width = 84.dp, height = 13.dp))
    }
}

/** The list could not be fetched. [onBack] is null where there is no map to go back to. */
@Composable
fun MedalsFailed(
    message: String,
    onRetry: () -> Unit,
    onBack: (() -> Unit)?,
) {
    val colors = LakbayTheme.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SvgArt(if (colors.isDark) "medal-failed-dark" else "medal-failed-light", 150.dp, Modifier.clipToBounds())
        Heading(
            "Your medals didn’t load",
            Modifier.padding(top = Space.xl),
            style = LakbayType.titleMd,
            align = TextAlign.Center,
        )
        Text(
            message,
            Modifier.padding(top = Space.m, bottom = Space.xl),
            style = LakbayType.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        LakbayButton("Try again", onRetry, Modifier.fillMaxWidth())
        if (onBack != null) LinkButton("Back to map", onBack, Modifier.fillMaxWidth().padding(top = Space.s))
    }
}
