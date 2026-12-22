package ph.lakbay.medals.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.lakbay.core.Landmark
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.fieldColor

/** Debug-only screen to check the medals, their colours and the locked look. Not part of release builds. */
class MedalPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LakbayTheme {
                Surface(Modifier.fillMaxSize()) {
                    MedalPreview()
                }
            }
        }
    }
}

@Composable
private fun MedalPreview() {
    var locked by remember { mutableStateOf(false) }
    Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Medal preview (debug build)", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Locked look  ")
                Switch(checked = locked, onCheckedChange = { locked = it })
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(LandmarkCatalogue.landmarks, key = { it.id }) { MedalRow(it, locked) }
        }
    }
}

@Composable
private fun MedalRow(
    landmark: Landmark,
    locked: Boolean,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 14.dp, height = 96.dp).background(landmark.fieldColor))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text("${landmark.number}. ${landmark.name}", style = MaterialTheme.typography.titleSmall)
            Text(
                "${landmark.fieldColorHex}  ${landmark.shape.name.lowercase()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(landmark.id, style = MaterialTheme.typography.bodySmall)
        }
        MedalImage(landmark.id, Modifier.height(96.dp).size(96.dp), locked = locked, maxPx = 256)
        MedalImage(landmark.id, Modifier.padding(start = 8.dp).size(96.dp), back = true, locked = locked, maxPx = 256)
    }
}
