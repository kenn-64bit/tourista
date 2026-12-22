package ph.lakbay.medals.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.getOrNull
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.theme.LakbayTheme

private enum class CodeKind(
    val label: String,
) {
    FRESH_TABLET("Fresh tablet code"),
    PRINTED("Printed sign"),
    OLD_TABLET("Tablet code from a minute ago"),
    EDITED("Edited code (cut short)"),
    UNKNOWN_STATION("Code for a station that does not exist"),
}

/** Debug-only control panel for demo mode: accounts, simulated location, forced answers, a scan tester, admin. */
class DemoControlActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val backend = (application as LakbayApp).backend
        setContent {
            LakbayTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (backend is DemoBackend) {
                        DemoControl(backend)
                    } else {
                        Text("This build is not using the demo backend.", Modifier.safeDrawingPadding().padding(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoControl(backend: DemoBackend) {
    var tick by remember { mutableIntStateOf(0) }
    val refresh = { tick++ }
    val scope = rememberCoroutineScope()
    var landmarkIndex by remember { mutableIntStateOf(3) }
    var kind by remember { mutableStateOf(CodeKind.PRINTED) }
    var result by remember { mutableStateOf("Nothing scanned yet") }
    val landmark = LandmarkCatalogue.landmarks[landmarkIndex]
    // Every action bumps tick, which re-reads the demo data below.
    val state = remember(tick) { backend.snapshot() }
    val session = remember(tick) { backend.currentSession() }
    val catalogue = remember(tick) { backend.catalogue().getOrNull() }

    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Demo mode", style = MaterialTheme.typography.headlineSmall)
        Text(
            "No server. Everything is saved on this phone only. Emails and password resets accept the code " +
                "${DemoBackend.CODE}. Demo mode cannot check signatures (the server tests prove that), and demo " +
                "stations exist for every landmark from the start: the real server only accepts a station an " +
                "admin created. Real GPS is used by the scanner screen, not by this tester.",
            style = MaterialTheme.typography.bodySmall,
        )
        HorizontalDivider()

        Text("Account", style = MaterialTheme.typography.titleMedium)
        Text(session?.let { "Signed in as ${it.email}" } ?: "Signed out")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                backend.signInAs(admin = false)
                refresh()
            }) { Text("Collector") }
            Button(onClick = {
                backend.signInAs(admin = true)
                refresh()
            }) { Text("Admin") }
            OutlinedButton(onClick = {
                backend.signOut()
                refresh()
            }) { Text("Sign out") }
        }
        Text("demo@lakbay.test and admin@lakbay.test, password password123", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()

        Text("Where the phone pretends to be", style = MaterialTheme.typography.titleMedium)
        DemoLocation.entries.forEach { loc ->
            Row(
                Modifier.fillMaxWidth().selectable(state.location == loc, role = Role.RadioButton) {
                    backend.setLocation(loc)
                    refresh()
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = state.location == loc, onClick = null)
                Text(loc.label, Modifier.padding(start = 8.dp))
            }
        }
        HorizontalDivider()

        Text("Force the answer to every scan", style = MaterialTheme.typography.titleMedium)
        Dropdown(
            label = state.forcedStatus?.wire ?: "Use the real rules",
            options = listOf("Use the real rules") + ClaimStatus.entries.map { it.wire },
        ) { index ->
            backend.setForcedStatus(if (index == 0) null else ClaimStatus.entries[index - 1])
            refresh()
        }
        HorizontalDivider()

        Text("Try a scan", style = MaterialTheme.typography.titleMedium)
        Dropdown(
            label = "${landmark.number}. ${landmark.name}",
            options =
                LandmarkCatalogue.landmarks.map {
                    "${it.number}. ${it.name}"
                },
        ) {
            landmarkIndex = it
        }
        Dropdown(label = kind.label, options = CodeKind.entries.map { it.label }) { kind = CodeKind.entries[it] }
        val payload = payloadFor(kind, landmark.id)
        SelectionContainer { Text(payload, style = MaterialTheme.typography.bodySmall) }
        Button(onClick = {
            scope.launch {
                val r = withContext(Dispatchers.IO) { backend.claimMedal(payload, null) }
                result =
                    when (r) {
                        is ApiResult.Ok -> "${r.value.status.wire}" + (r.value.landmarkId?.let { " ($it)" } ?: "")
                        is ApiResult.Failure -> "Could not scan: ${r.error}"
                    }
                refresh()
            }
        }) { Text("Scan this code") }
        Text("Result: $result", style = MaterialTheme.typography.titleSmall)
        HorizontalDivider()

        Text("Medals", style = MaterialTheme.typography.titleMedium)
        if (catalogue == null) {
            Text("Sign in to see them.")
        } else {
            catalogue.landmarks.forEach { l ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        (if (l.earned) "[x] " else "[ ] ") + l.name + if (l.open) "" else " (closed)",
                        Modifier.weight(1f),
                    )
                    val enabled = l.enabled
                    if (enabled != null) {
                        Switch(checked = enabled, onCheckedChange = {
                            backend.setLandmarkEnabled(l.id, it)
                            refresh()
                        })
                    }
                }
            }
            catalogue.regions.forEach { r ->
                val enabled = r.enabled
                if (enabled != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Region: ${r.name}", Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = {
                            backend.setRegionEnabled(r.id, it)
                            refresh()
                        })
                    }
                }
            }
        }
        HorizontalDivider()
        OutlinedButton(onClick = {
            backend.resetAll()
            result = "Nothing scanned yet"
            refresh()
        }) { Text("Reset all demo data") }
    }
}

private fun payloadFor(
    kind: CodeKind,
    landmarkId: String,
): String {
    val now = System.currentTimeMillis()
    return when (kind) {
        CodeKind.FRESH_TABLET -> DemoCodes.tabletPayload(landmarkId, now)
        CodeKind.PRINTED -> DemoCodes.printedPayload(landmarkId)
        CodeKind.OLD_TABLET -> DemoCodes.tabletPayload(landmarkId, now - OLD_MS)
        CodeKind.EDITED -> DemoCodes.printedPayload(landmarkId).dropLast(1)
        CodeKind.UNKNOWN_STATION -> "LKP1.00000000-0000-4000-8000-000000000000.${DemoCodes.PLACEHOLDER_SIGNATURE}"
    }
}

private const val OLD_MS = 60_000L

@Composable
private fun Dropdown(
    label: String,
    options: List<String>,
    onPick: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, Modifier.fillMaxWidth()) { Text(label) }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        options.forEachIndexed { i, text ->
            DropdownMenuItem(text = { Text(text) }, onClick = {
                onPick(i)
                open = false
            })
        }
    }
}
