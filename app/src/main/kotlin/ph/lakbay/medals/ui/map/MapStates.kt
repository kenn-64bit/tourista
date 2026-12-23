package ph.lakbay.medals.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.components.HexagonShape
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.SheetSurface
import ph.lakbay.medals.ui.components.Skeleton
import ph.lakbay.medals.ui.components.Spinner
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.FixedColors
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

private const val LOADING_MAP_ALPHA = 0.35f

/** The Map tab while the landmarks are on their way: a faint map and the shape of the sheet. */
@Composable
fun MapLoading() {
    val colors = LakbayTheme.colors
    // Its own handle, so this camera is not remembered in place of the one that frames the landmarks.
    val handle = remember { MapHandle() }
    Box(Modifier.fillMaxSize()) {
        LandmarkMap(
            emptyList(),
            null,
            null,
            handle,
            onTap = {},
            onGroup = {},
            modifier = Modifier.fillMaxSize().alpha(LOADING_MAP_ALPHA),
        )
        SearchButton({}, Modifier.statusBarsPadding().padding(start = Space.l, end = Space.l, top = Space.s))
        Row(
            Modifier
                .align(Alignment.Center)
                .padding(bottom = 120.dp)
                .heightIn(min = 48.dp)
                .background(FixedColors.loadingPill, RoundedCornerShape(Corners.control))
                .padding(horizontal = Space.l),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spinner(FixedColors.onLoadingPill, Modifier.size(22.dp))
            Text("Finding landmarks", style = LakbayType.label, color = FixedColors.onLoadingPill)
        }
        SheetSurface(Modifier.align(Alignment.BottomCenter), top = 24.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Skeleton(Modifier.size(width = 83.dp, height = 92.dp), HexagonShape)
                Column(Modifier.weight(1f).padding(top = 21.dp)) {
                    Skeleton(Modifier.fillMaxWidth(fraction = 0.9f).height(22.dp))
                    Skeleton(Modifier.padding(top = 12.dp).fillMaxWidth(fraction = 0.6f).height(15.dp))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = Space.l),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Skeleton(Modifier.weight(1f).height(52.dp))
                Skeleton(Modifier.weight(1f).height(52.dp))
            }
        }
    }
}

/** "Offline." and how old the saved map is, under the search box. */
@Composable
fun OfflineBanner(
    saved: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    val text =
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Offline. ") }
            append(saved ?: "Parts of the map may be missing")
        }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(colors.surfaceCard, RoundedCornerShape(Corners.control))
            .padding(horizontal = 14.dp, vertical = Space.m),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon("offline", colors.textOnCard)
        Text(text, style = LakbayType.body, color = colors.textOnCard)
    }
}
