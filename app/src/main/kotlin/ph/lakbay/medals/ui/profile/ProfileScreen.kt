package ph.lakbay.medals.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Profile
import ph.lakbay.core.auth.plainMessage

/** What the person sees after leaving the profile, shown on the sign-in screen. */
const val NOTICE_SIGNED_OUT = "You are signed out."
const val NOTICE_DELETED = "Your account and all its medals were deleted."

/**
 * Profile (spec section 5): who you are, sign out and delete account, and Manage landmarks for admins ([onManage]).
 * [onLeft] is called with the sentence to show on the sign-in screen.
 */
@Composable
fun ProfileScreen(
    api: LakbayApi,
    email: String,
    onLeft: (String?) -> Unit,
    onManage: () -> Unit = {},
) {
    var attempt by remember { mutableIntStateOf(0) }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(attempt) {
        when (val result = withContext(Dispatchers.IO) { api.profile() }) {
            is ApiResult.Ok -> {
                profile = result.value
                problem = null
            }

            is ApiResult.Failure -> {
                problem = result.error.plainMessage()
                // The session is gone (for example deleted elsewhere): go back to the sign-in screen.
                if (result.error == ApiError.NOT_SIGNED_IN) onLeft(null)
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        profile?.let {
            Text(it.displayName, style = MaterialTheme.typography.titleLarge)
            Text(email)
            if (it.isAdmin) Text("Admin", color = MaterialTheme.colorScheme.secondary)
        }
        problem?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            if (profile == null) TextButton(onClick = { attempt++ }) { Text("Try again") }
        }
        if (profile?.isAdmin == true) {
            OutlinedButton(onClick = onManage, modifier = Modifier.fillMaxWidth()) { Text("Manage landmarks") }
        }
        Button(
            onClick = {
                busy = true
                scope.launch {
                    withContext(Dispatchers.IO) { api.signOut() }
                    busy = false
                    onLeft(NOTICE_SIGNED_OUT)
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Sign out") }
        OutlinedButton(
            onClick = { confirmDelete = true },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("Delete your account?") },
            text = { Text("This erases your account and every medal you have collected. It cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { api.deleteAccount() }
                            busy = false
                            confirmDelete = false
                            when (result) {
                                is ApiResult.Ok -> onLeft(NOTICE_DELETED)
                                is ApiResult.Failure -> problem = result.error.plainMessage()
                            }
                        }
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false }) { Text("Keep it") } },
        )
    }
}
