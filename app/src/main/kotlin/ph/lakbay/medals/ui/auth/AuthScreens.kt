package ph.lakbay.medals.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Session
import ph.lakbay.core.auth.AuthFlow
import ph.lakbay.core.auth.AuthScreen
import ph.lakbay.core.auth.AuthState

/** Only the screen, email and notice survive a rotation. Passwords and codes are never saved. */
private val AuthStateSaver: Saver<AuthState, Any> =
    listSaver(
        save = { listOf(it.screen.name, it.email, it.notice.orEmpty()) },
        restore = { AuthState(AuthScreen.valueOf(it[0]), it[1], null, it[2].ifEmpty { null }) },
    )

/**
 * The five account screens of spec section 5. [onSignedIn] is called with the new session once the server has signed the person in
 * (after sign-in, the sign-up code, or a password reset).
 */
@Composable
fun AuthHost(
    api: LakbayApi,
    initialNotice: String?,
    onSignedIn: (Session) -> Unit,
) {
    val flow = remember(api) { AuthFlow(api) }
    var state by rememberSaveable(stateSaver = AuthStateSaver) { mutableStateOf(AuthState(notice = initialNotice)) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Runs one server call off the main thread. A second tap while one is running is ignored.
    val run: (suspend (AuthState) -> AuthState) -> Unit = { call ->
        if (!busy) {
            busy = true
            scope.launch {
                val next = call(state)
                busy = false
                state = next.copy(session = null)
                next.session?.let(onSignedIn)
            }
        }
    }
    val io: ((AuthState) -> AuthState) -> (suspend (AuthState) -> AuthState) = { f ->
        { s -> withContext(Dispatchers.IO) { f(s) } }
    }
    val go: (AuthScreen) -> Unit = { if (!busy) state = flow.goTo(state, it) }

    when (state.screen) {
        AuthScreen.SIGN_IN -> {
            SignInScreen(state, busy, go) { email, pw -> run(io { flow.signIn(it, email, pw) }) }
        }

        AuthScreen.CREATE_ACCOUNT -> {
            CreateAccountScreen(state, busy, go) { name, email, pw, again ->
                run(io { flow.createAccount(it, name, email, pw, again) })
            }
        }

        AuthScreen.EMAIL_CODE -> {
            EmailCodeScreen(state, busy, go) { code -> run(io { flow.confirmEmail(it, code) }) }
        }

        AuthScreen.FORGOT_PASSWORD -> {
            ForgotPasswordScreen(state, busy, go) { email -> run(io { flow.requestReset(it, email) }) }
        }

        AuthScreen.NEW_PASSWORD -> {
            NewPasswordScreen(state, busy, go) { code, pw, again ->
                run(io { flow.resetPassword(it, code, pw, again) })
            }
        }
    }
}

@Composable
private fun SignInScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    submit: (String, String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    AuthPage("Sign in", state, busy) {
        EmailField(email, { email = it })
        PasswordField("Password", password, { password = it }, ImeAction.Done) { submit(email, password) }
        PrimaryButton("Sign in", busy) { submit(email, password) }
        LinkButton("Forgot password?", busy) { go(AuthScreen.FORGOT_PASSWORD) }
        LinkButton("Create account", busy) { go(AuthScreen.CREATE_ACCOUNT) }
    }
}

@Composable
private fun CreateAccountScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    submit: (String, String, String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    AuthPage("Create account", state, busy) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name shown on your profile") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        EmailField(email, { email = it })
        PasswordField("Password (8 or more characters)", password, { password = it }, ImeAction.Next) {}
        PasswordField("Password again", again, { again = it }, ImeAction.Done) { submit(name, email, password, again) }
        PrimaryButton("Create account", busy) { submit(name, email, password, again) }
        LinkButton("I already have an account", busy) { go(AuthScreen.SIGN_IN) }
    }
}

@Composable
private fun EmailCodeScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    submit: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AuthPage("Enter your code", state, busy) {
        CodeField(code, { code = it }) { submit(code) }
        PrimaryButton("Confirm", busy) { submit(code) }
        Text("Code too old? Go back and create the account again to get a new one.")
        LinkButton("Back to sign in", busy) { go(AuthScreen.SIGN_IN) }
    }
}

@Composable
private fun ForgotPasswordScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    submit: (String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    AuthPage("Forgot password", state, busy) {
        Text("Enter your email. We will send you a code to choose a new password.")
        EmailField(email, { email = it }, ImeAction.Done) { submit(email) }
        PrimaryButton("Send code", busy) { submit(email) }
        LinkButton("Back to sign in", busy) { go(AuthScreen.SIGN_IN) }
    }
}

@Composable
private fun NewPasswordScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    submit: (String, String, String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    AuthPage("New password", state, busy) {
        CodeField(code, { code = it }, ImeAction.Next) {}
        PasswordField("New password (8 or more characters)", password, { password = it }, ImeAction.Next) {}
        PasswordField("New password again", again, { again = it }, ImeAction.Done) { submit(code, password, again) }
        PrimaryButton("Save password", busy) { submit(code, password, again) }
        LinkButton("Back to sign in", busy) { go(AuthScreen.SIGN_IN) }
    }
}

// ---------------------------------------------------------------------------------------------- shared pieces

@Composable
private fun AuthPage(
    title: String,
    state: AuthState,
    busy: Boolean,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        state.notice?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        content()
        if (busy) Text("Please wait…", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmailField(
    value: String,
    onChange: (String) -> Unit,
    ime: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    FieldBase("Email", value, onChange, KeyboardType.Email, ime, VisualTransformation.None, onDone)
}

@Composable
private fun CodeField(
    value: String,
    onChange: (String) -> Unit,
    ime: ImeAction = ImeAction.Done,
    onDone: () -> Unit,
) {
    FieldBase("Code from the email", value, onChange, KeyboardType.Number, ime, VisualTransformation.None, onDone)
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    ime: ImeAction,
    onDone: () -> Unit,
) {
    FieldBase(label, value, onChange, KeyboardType.Password, ime, PasswordVisualTransformation(), onDone)
}

@Composable
private fun FieldBase(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType,
    ime: ImeAction,
    transformation: VisualTransformation,
    onDone: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PrimaryButton(
    text: String,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(text) }
}

@Composable
private fun LinkButton(
    text: String,
    busy: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(text) }
}
