package ph.lakbay.medals.ui.medals

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.lakbay.core.gallery.LandmarkSearch
import ph.lakbay.core.gallery.MedalEntry
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.map.openDirections
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space
import java.time.ZoneId

private const val DETAIL_MEDAL = 255

/** One collected medal (design section 8.4): the medal, when it was collected, the place and Directions. */
@Composable
fun MedalDetailScreen(
    entry: MedalEntry,
    onBack: () -> Unit,
    online: Boolean,
) {
    val colors = LakbayTheme.colors
    val context: Context = LocalContext.current
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        IconAction("back", "Back to medals", onBack, Modifier.padding(start = Space.m))
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FlippableMedal(entry.id, entry.landmark.name, Modifier.size(DETAIL_MEDAL.dp))
            Heading(
                entry.landmark.name,
                Modifier.padding(top = 12.dp),
                style = LakbayType.titleXl,
                align = TextAlign.Center,
            )
            val at = entry.server.earnedAtMillis
            val collected =
                if (at == null) "Collected" else "Collected ${LandmarkSearch.longDate(at, ZoneId.systemDefault())}"
            Text(
                collected,
                Modifier.padding(top = 6.dp),
                style = LakbayType.body,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            Text(
                entry.landmark.description,
                Modifier.fillMaxWidth().padding(top = 48.dp),
                style = LakbayType.body,
                color = colors.textPrimary,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon("place", colors.textSecondary, size = 22.dp)
                Column {
                    Text(
                        entry.landmark.town,
                        style = LakbayType.body.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                    if (!entry.server.open) {
                        Text("Closed for now", style = LakbayType.body, color = colors.textSecondary)
                    }
                }
            }
            LakbayButton(
                "Directions",
                { openDirections(context, entry) },
                Modifier.fillMaxWidth().padding(top = 24.dp),
                kind = ButtonKind.SECOND,
                ready = online,
            )
            if (!online) {
                Text(
                    "Directions need a connection.",
                    Modifier.padding(top = Space.m),
                    style = LakbayType.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }
}
