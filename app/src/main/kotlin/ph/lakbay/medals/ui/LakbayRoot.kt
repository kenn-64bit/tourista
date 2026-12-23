package ph.lakbay.medals.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Session
import ph.lakbay.medals.ui.auth.AuthHost
import ph.lakbay.medals.ui.components.TabTransition
import ph.lakbay.medals.ui.shell.MainShell

/**
 * Decides between the account screens and the signed-in app. [resumeTick] changes every time the app comes back to
 * the front, so a sign-in or sign-out done elsewhere (the debug demo panel) is noticed.
 */
@Composable
fun LakbayRoot(
    api: LakbayApi,
    resumeTick: Int,
) {
    var checked by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<Session?>(null) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    // A new collector starts on the collection rather than the map.
    var isNew by rememberSaveable { mutableStateOf(false) }

    // Counts sign-ins and sign-outs, so a session check that started earlier cannot overwrite a newer result.
    var epoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(resumeTick) {
        val started = epoch
        val found = withContext(Dispatchers.IO) { api.currentSession() }
        if (epoch == started) session = found
        checked = true
    }

    Surface(Modifier.fillMaxSize()) {
        if (!checked) return@Surface
        // Signing in or out cross-fades. The leaving side keeps the session it had.
        TabTransition(session, order = { 0 }, key = { it == null }) { current ->
            if (current == null) {
                AuthHost(api, notice) { signedIn, newAccount ->
                    epoch++
                    notice = null
                    isNew = newAccount
                    session = signedIn
                }
            } else {
                MainShell(api, current.email, resumeTick, isNew) { next ->
                    epoch++
                    notice = next
                    session = null
                }
            }
        }
    }
}
