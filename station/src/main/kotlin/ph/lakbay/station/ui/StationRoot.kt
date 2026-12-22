package ph.lakbay.station.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.lakbay.core.station.StationApi
import ph.lakbay.station.data.StationStore
import ph.lakbay.station.data.StoredStation

/** Unpaired: the pairing screen. Paired: the changing QR. Disconnecting returns to the pairing screen. */
@Composable
fun StationRoot(
    api: StationApi,
    store: StationStore,
) {
    var stored by remember { mutableStateOf<StoredStation?>(store.load()) }
    val current = stored
    if (current == null) {
        PairScreen(api) {
            store.save(it)
            stored = it
        }
    } else {
        ShowScreen(api, current) {
            store.clear()
            stored = null
        }
    }
}
