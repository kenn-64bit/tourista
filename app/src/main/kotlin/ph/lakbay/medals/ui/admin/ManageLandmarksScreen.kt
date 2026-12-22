package ph.lakbay.medals.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.admin.ManageGroup
import ph.lakbay.core.admin.ManageList
import ph.lakbay.core.admin.ManageRow
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.StationSetup
import ph.lakbay.core.auth.plainMessage

/**
 * Manage landmarks (spec section 5), for admins: a switch for each region and landmark, and Set up QR for each
 * landmark. The server checks that the caller is an admin on every call; this screen only asks.
 */
@Composable
fun ManageLandmarksScreen(
    api: LakbayApi,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    onSignedOut: () -> Unit,
) {
    var reload by remember { mutableIntStateOf(0) }
    var groups by remember { mutableStateOf<List<ManageGroup>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var setupFor by remember { mutableStateOf<ManageRow?>(null) }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    LaunchedEffect(reload) {
        when (val result = withContext(Dispatchers.IO) { api.catalogue() }) {
            is ApiResult.Ok -> {
                groups = ManageList.groups(result.value)
            }

            is ApiResult.Failure -> {
                if (result.error == ApiError.NOT_SIGNED_IN) onSignedOut()
                problem = result.error.plainMessage()
            }
        }
    }

    // Runs one admin call, then asks again so the screen shows what the server now holds.
    fun change(call: () -> ApiResult<Unit>) {
        busy = true
        problem = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { call() }
            if (result is ApiResult.Failure) problem = result.error.plainMessage() else onChanged()
            reload++
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Manage landmarks",
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            TextButton(onClick = onBack) { Text("Done") }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            groups?.forEach { group ->
                item(key = "region-${group.regionId}") {
                    SwitchRow(group.regionName, "Whole region", group.regionEnabled, !busy, bold = true) { on ->
                        change { api.setRegionEnabled(group.regionId, on) }
                    }
                }
                items(group.rows, key = { it.id }) { row ->
                    Column {
                        SwitchRow(
                            row.name,
                            if (ManageList.isLive(group, row)) row.town else "${row.town} · hidden from visitors",
                            row.enabled,
                            !busy,
                        ) { on -> change { api.setLandmarkEnabled(row.id, on) } }
                        OutlinedButton(onClick = { setupFor = row }, enabled = !busy) { Text("Set up QR") }
                        HorizontalDivider(Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }

    setupFor?.let { row ->
        SetUpQrDialog(api, row, onClose = { setupFor = null })
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    bold: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** Set up QR: pair a tablet (a one-time code, good for 24 hours), make a printed sign, or disconnect the tablets. */
@Composable
private fun SetUpQrDialog(
    api: LakbayApi,
    row: ManageRow,
    onClose: () -> Unit,
) {
    var result by remember { mutableStateOf<StationSetup?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun create(printed: Boolean) {
        busy = true
        scope.launch {
            when (val answer = withContext(Dispatchers.IO) { api.createStation(row.id, printed) }) {
                is ApiResult.Ok -> {
                    result = answer.value
                    message = null
                }

                is ApiResult.Failure -> {
                    message = answer.error.plainMessage()
                }
            }
            busy = false
        }
    }

    fun revoke() {
        busy = true
        scope.launch {
            message =
                when (val answer = withContext(Dispatchers.IO) { api.revokeStations(row.id) }) {
                    is ApiResult.Ok -> "Disconnected ${answer.value} tablet or sign. Set up again to use this landmark."
                    is ApiResult.Failure -> answer.error.plainMessage()
                }
            result = null
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Set up QR: ${row.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val made = result
                when {
                    made?.pairingCode != null -> {
                        Text("Type this code into the tablet. It works once, within 24 hours.")
                        Text(made.pairingCode.orEmpty(), style = MaterialTheme.typography.headlineMedium)
                    }

                    made?.printedCode != null -> {
                        Text("Print this code as a QR sign for the landmark. It never changes.")
                        Text(made.printedCode.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    }

                    else -> {
                        OutlinedButton(
                            { create(false) },
                            Modifier.fillMaxWidth(),
                            enabled = !busy,
                        ) { Text("Pair a tablet") }
                        OutlinedButton(
                            { create(true) },
                            Modifier.fillMaxWidth(),
                            enabled = !busy,
                        ) { Text("Printed sign") }
                        OutlinedButton({ revoke() }, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text("Disconnect all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Close") } },
    )
}
