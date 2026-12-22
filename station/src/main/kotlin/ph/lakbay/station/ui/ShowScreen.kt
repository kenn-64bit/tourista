package ph.lakbay.station.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.station.PinGate
import ph.lakbay.core.station.StationApi
import ph.lakbay.core.station.StationClock
import ph.lakbay.core.station.StationCodes
import ph.lakbay.core.station.StationMessages
import ph.lakbay.core.station.StationPin
import ph.lakbay.station.data.StoredStation

/**
 * The tablet at the landmark: a QR code that changes every 15 seconds. It needs the internet only to keep its clock
 * right. Long-press the landmark name for staff controls (PIN first).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShowScreen(
    api: StationApi,
    stored: StoredStation,
    onDisconnect: () -> Unit,
) {
    val codes = remember(stored.station) { StationCodes(stored.station) }
    var clock by remember { mutableStateOf(StationClock()) }
    var localNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var staff by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(api) {
        while (true) {
            val before = System.currentTimeMillis()
            val result = withContext(Dispatchers.IO) { api.serverTimeMillis() }
            val after = System.currentTimeMillis()
            if (result is ApiResult.Ok) clock = StationClock.fromServer(result.value, before, after)
            // Offline: keep the last offset. Retry sooner if the clock was never set.
            delay(if (result is ApiResult.Ok) SYNC_MILLIS else RETRY_MILLIS)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            localNow = System.currentTimeMillis()
            delay(TICK_MILLIS)
        }
    }

    val now = clock.now(localNow)
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!locked) {
            QrImage(codes.codeAt(now), Modifier.weight(1f, fill = false).widthIn(max = 640.dp).fillMaxWidth())
        }
        Text(
            if (locked) "${stored.station.landmarkName}\nScreen locked" else stored.station.landmarkName,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.combinedClickable(
                    onClick = {},
                    onLongClickLabel = "Staff controls",
                    onLongClick = { asking = true },
                ),
        )
    }

    if (asking) {
        PinDialog(
            stored,
            onCorrect = {
                asking = false
                staff = true
            },
            onCancel = { asking = false },
        )
    }
    if (staff) {
        StaffDialog(
            stationName = stored.station.landmarkName,
            locked = locked,
            onToggleLock = {
                locked = !locked
                staff = false
            },
            onDisconnect = {
                staff = false
                onDisconnect()
            },
            onClose = { staff = false },
        )
    }
}

@Composable
private fun PinDialog(
    stored: StoredStation,
    onCorrect: () -> Unit,
    onCancel: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val gate = remember { PinGate() }
    var attempt by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(attempt) {
        val tried = attempt ?: return@LaunchedEffect
        val right = withContext(Dispatchers.Default) { StationPin.matches(tried, stored.pinSalt, stored.pinHash) }
        if (right) {
            gate.recordRight()
            onCorrect()
        } else {
            gate.recordWrong(System.currentTimeMillis())
            val wait = gate.waitMillis(System.currentTimeMillis())
            message =
                if (wait >
                    0
                ) {
                    StationMessages.waitForPin((wait + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND)
                } else {
                    StationMessages.WRONG_PIN
                }
            pin = ""
        }
        attempt = null
        checking = false
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Staff PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    pin,
                    { pin = it.filter(Char::isDigit).take(StationPin.MAX_LENGTH) },
                    singleLine = true,
                    enabled = !checking,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !checking && StationPin.isValid(pin),
                onClick = {
                    val wait = gate.waitMillis(System.currentTimeMillis())
                    if (wait > 0) {
                        message = StationMessages.waitForPin((wait + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND)
                    } else {
                        checking = true
                        attempt = pin
                    }
                },
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun StaffDialog(
    stationName: String,
    locked: Boolean,
    onToggleLock: () -> Unit,
    onDisconnect: () -> Unit,
    onClose: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stationName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirming) {
                    Text("This tablet forgets its secret and PIN. It must be paired again with a new code.")
                    OutlinedButton(onDisconnect, Modifier.fillMaxWidth()) {
                        Text("Yes, disconnect", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    OutlinedButton(
                        onToggleLock,
                        Modifier.fillMaxWidth(),
                    ) { Text(if (locked) "Unlock the screen" else "Lock the screen") }
                    OutlinedButton({ confirming = true }, Modifier.fillMaxWidth()) {
                        Text("Disconnect this tablet", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

private const val SYNC_MILLIS = 5 * 60 * 1000L
private const val RETRY_MILLIS = 15 * 1000L
private const val TICK_MILLIS = 250L
private const val MILLIS_PER_SECOND = 1000L
