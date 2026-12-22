package ph.lakbay.station.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.station.PairedStation
import ph.lakbay.core.station.PairingCode
import ph.lakbay.core.station.StationApi
import ph.lakbay.core.station.StationMessages
import ph.lakbay.core.station.StationPin
import ph.lakbay.station.data.StoredStation

/** First run: type the one-time code from Set up QR, and choose the staff PIN. */
@Composable
fun PairScreen(
    api: StationApi,
    onPaired: (StoredStation) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var again by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val pinProblem =
        when {
            pin.isNotEmpty() &&
                !StationPin.isValid(
                    pin,
                )
            -> "The PIN is ${StationPin.MIN_LENGTH} to ${StationPin.MAX_LENGTH} digits."

            again.isNotEmpty() && again != pin -> "The two PINs do not match."

            else -> null
        }
    val ready = PairingCode.isPlausible(code) && StationPin.isValid(pin) && pin == again && !busy

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Pair this tablet",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text("Ask an admin for a pairing code: Manage landmarks, Set up QR, Pair a tablet.")
            OutlinedTextField(
                code,
                { code = it.take(MAX_CODE_TEXT) },
                Modifier.fillMaxWidth(),
                label = { Text("Pairing code") },
                singleLine = true,
                enabled = !busy,
            )
            OutlinedTextField(
                pin,
                { pin = it.filter(Char::isDigit).take(StationPin.MAX_LENGTH) },
                Modifier.fillMaxWidth(),
                label = { Text("Staff PIN") },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            OutlinedTextField(
                again,
                { again = it.filter(Char::isDigit).take(StationPin.MAX_LENGTH) },
                Modifier.fillMaxWidth(),
                label = { Text("Type the PIN again") },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            (pinProblem ?: problem)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    busy = true
                    problem = null
                    scope.launch {
                        val result: ApiResult<PairedStation> = withContext(Dispatchers.IO) { api.pair(code) }
                        when (result) {
                            is ApiResult.Ok -> {
                                val salt = StationPin.newSalt()
                                val hash = withContext(Dispatchers.Default) { StationPin.hash(pin, salt) }
                                onPaired(StoredStation(result.value, salt, hash))
                            }

                            is ApiResult.Failure -> {
                                problem = StationMessages.forPairing(result.error)
                                busy = false
                            }
                        }
                    }
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "Pairing…" else "Pair") }
        }
    }
}

private const val MAX_CODE_TEXT = 24
