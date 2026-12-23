package ph.lakbay.medals.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Session
import ph.lakbay.core.auth.AuthFlow
import ph.lakbay.core.auth.AuthScreen
import ph.lakbay.core.auth.AuthState
import ph.lakbay.core.auth.FormRules
import ph.lakbay.core.auth.plainMessage
import ph.lakbay.medals.ui.components.AlertBox
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.LakbayTextField
import ph.lakbay.medals.ui.components.LinkButton
import ph.lakbay.medals.ui.components.LocalLeaving
import ph.lakbay.medals.ui.components.PageTransition
import ph.lakbay.medals.ui.components.Toast
import ph.lakbay.medals.ui.components.ToastHost
import ph.lakbay.medals.ui.components.ToastKind
import ph.lakbay.medals.ui.components.ToastState
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

private data class Shown(
    val welcome: Boolean,
    val state: AuthState,
)

private fun depthOf(screen: AuthScreen) =
    when (screen) {
        AuthScreen.SIGN_IN, AuthScreen.CREATE_ACCOUNT -> 1
        AuthScreen.EMAIL_CODE, AuthScreen.FORGOT_PASSWORD -> 2
        AuthScreen.NEW_PASSWORD -> 3
    }

/** Only the screen, email and notice survive a rotation. Passwords and codes are never saved. */
private val AuthStateSaver: Saver<AuthState, Any> =
    listSaver(
        save = { listOf(it.screen.name, it.email, it.notice.orEmpty()) },
        restore = { AuthState(AuthScreen.valueOf(it[0]), it[1], null, it[2].ifEmpty { null }) },
    )

/**
 * Welcome, sign up, sign in and the code and password screens. [onSignedIn] is called once the server has signed
 * the person in, with true when the account is new.
 */
@Composable
fun AuthHost(
    api: LakbayApi,
    initialNotice: String?,
    onSignedIn: (Session, Boolean) -> Unit,
) {
    val flow = remember(api) { AuthFlow(api) }
    var state by rememberSaveable(stateSaver = AuthStateSaver) { mutableStateOf(AuthState()) }
    var welcome by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Runs one server call off the main thread. A second tap while one is running is ignored.
    val run: (Boolean, (AuthState) -> AuthState) -> Unit = { newAccount, call ->
        if (!busy) {
            busy = true
            scope.launch {
                val next = withContext(Dispatchers.IO) { call(state) }
                busy = false
                state = next.copy(session = null)
                next.session?.let { onSignedIn(it, newAccount) }
            }
        }
    }
    val go: (AuthScreen) -> Unit = {
        if (!busy) {
            welcome = false
            state = flow.goTo(state, it)
        }
    }
    val back: () -> Unit = {
        if (!busy) {
            when (state.screen) {
                AuthScreen.SIGN_IN, AuthScreen.CREATE_ACCOUNT -> welcome = true
                else -> state = flow.goTo(state, AuthScreen.SIGN_IN)
            }
        }
    }

    BackHandler(enabled = !welcome && !LocalLeaving.current, onBack = back)

    PageTransition(
        Shown(welcome, state),
        depth = { if (it.welcome) 0 else depthOf(it.state.screen) },
        key = { if (it.welcome) null else it.state.screen },
    ) { shown ->
        if (shown.welcome) {
            WelcomeScreen(initialNotice, { go(AuthScreen.CREATE_ACCOUNT) }, { go(AuthScreen.SIGN_IN) })
            return@PageTransition
        }
        val page = shown.state
        when (page.screen) {
            AuthScreen.SIGN_IN -> {
                SignInScreen(page, busy, go, back) { email, pw -> run(false) { flow.signIn(it, email, pw) } }
            }

            AuthScreen.CREATE_ACCOUNT -> {
                CreateAccountScreen(page, busy, go, back) { name, email, pw ->
                    // The design has one password box, so it stands for both of the flow's.
                    run(true) { flow.createAccount(it, name, email, pw, pw) }
                }
            }

            AuthScreen.EMAIL_CODE -> {
                EmailCodeScreen(page, busy, back) { code -> run(true) { flow.confirmEmail(it, code) } }
            }

            AuthScreen.FORGOT_PASSWORD -> {
                ForgotPasswordScreen(page, busy, back) { email -> run(false) { flow.requestReset(it, email) } }
            }

            AuthScreen.NEW_PASSWORD -> {
                NewPasswordScreen(page, busy, back) { code, pw ->
                    run(false) { flow.resetPassword(it, code, pw, pw) }
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(
    notice: String?,
    signUp: () -> Unit,
    signIn: () -> Unit,
) {
    val toasts = remember { ToastState().apply { notice?.let { show(Toast(ToastKind.INFO, it)) } } }
    Box(Modifier.fillMaxSize()) {
        AuthPage(null, hero = { WelcomeHero() }) {
            Text(
                "Visit landmarks, scan their markers and bring home a medal from each one.",
                Modifier.fillMaxWidth().padding(top = 10.dp),
                style = LakbayType.lead,
                color = LakbayTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            LakbayButton("Sign up", signUp, Modifier.fillMaxWidth().padding(top = 6.dp))
            LakbayButton("Sign in", signIn, Modifier.fillMaxWidth(), kind = ButtonKind.SECOND)
        }
        ToastHost(toasts, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/** The email field of every form: its problem shows after the person leaves it and goes when they edit it. */
@Composable
private fun EmailField(
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    ime: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    var left by rememberSaveable { mutableStateOf(false) }
    LakbayTextField(
        "Email",
        value,
        {
            left = false
            onChange(it)
        },
        error = if (left) FormRules.emailProblem(value) else null,
        enabled = enabled,
        keyboard = KeyboardType.Email,
        ime = ime,
        onDone = onDone,
        onLeave = { left = true },
    )
}

@Composable
private fun SignInScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    back: () -> Unit,
    submit: (String, String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    var passwordLeft by rememberSaveable { mutableStateOf(false) }
    // What was sent last: the button stays grey until one of the two changes.
    var sent by remember { mutableStateOf<Pair<String, String>?>(null) }
    val wrong = state.error == ApiError.INVALID_CREDENTIALS.plainMessage()
    val changed = sent != email.trim() to password
    val ready = FormRules.emailProblem(email) == null && password.isNotEmpty() && (!wrong || changed)
    val send = {
        if (ready) {
            sent = email.trim() to password
            submit(email, password)
        }
    }
    val failed = state.error != null

    AuthPage(
        back,
        hero = {
            AuthHero(
                "Sign in",
                if (failed) 264.dp else 336.dp,
                !failed,
                "aguinaldo-shrine",
                "sky-ranch",
                "Kumusta!",
                withMap = false,
            )
        },
    ) {
        Box(Modifier.height(6.dp))
        state.notice?.let { AlertBox(it) }
        state.error?.let {
            AlertBox(if (wrong) "That email and password don’t match. Change the password to try again." else it)
        }
        EmailField(email, { email = it }, !busy)
        LakbayTextField(
            "Password",
            password,
            {
                password = it
                passwordLeft = false
            },
            error = if (passwordLeft && password.isEmpty()) "Enter your password" else null,
            marked = (passwordLeft && password.isEmpty()) || (wrong && !changed),
            password = true,
            enabled = !busy,
            ime = ImeAction.Done,
            onDone = send,
            onLeave = { passwordLeft = true },
        )
        if (busy) {
            LakbayButton("Signing in", {}, Modifier.fillMaxWidth(), loading = true)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    LinkButton(
                        "Reset password",
                        { go(AuthScreen.FORGOT_PASSWORD) },
                        style = LakbayType.label.copy(textDecoration = TextDecoration.Underline),
                    )
                }
                LakbayButton("Sign in", send, Modifier.fillMaxWidth(), ready = ready)
            }
            SwitchLine("New to Lakbay?", "Sign up") { go(AuthScreen.CREATE_ACCOUNT) }
        }
    }
}

/** A new password with its two rules below it. */
@Composable
private fun NewPasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    onDone: () -> Unit,
) {
    var left by rememberSaveable { mutableStateOf(false) }
    val bad = left && !FormRules.acceptableNewPassword(value)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LakbayTextField(
            label,
            value,
            {
                left = false
                onChange(it)
            },
            marked = bad,
            password = true,
            enabled = enabled,
            ime = ImeAction.Done,
            onDone = onDone,
            onLeave = { left = true },
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PasswordRule("At least 8 characters", FormRules.longEnough(value), bad)
            PasswordRule("At least one number", FormRules.hasNumber(value), bad)
        }
    }
}

@Composable
private fun CreateAccountScreen(
    state: AuthState,
    busy: Boolean,
    go: (AuthScreen) -> Unit,
    back: () -> Unit,
    submit: (String, String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var nameLeft by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by remember { mutableStateOf("") }
    val ready =
        FormRules.nameProblem(name) == null &&
            FormRules.emailProblem(email) == null &&
            FormRules.acceptableNewPassword(password)
    val send = { if (ready) submit(name, email, password) }

    AuthPage(
        back,
        hero = {
            AuthHero("Sign up", 272.dp, false, "corregidor", "tagaytay-picnic-grove", "Mabuhay!", withMap = true)
        },
    ) {
        Box(Modifier.height(4.dp))
        state.error?.let { AlertBox(it) }
        LakbayTextField(
            "Name",
            name,
            {
                name = it
                nameLeft = false
            },
            error = if (nameLeft) FormRules.nameProblem(name) else null,
            enabled = !busy,
            onLeave = { nameLeft = true },
        )
        EmailField(email, { email = it }, !busy)
        NewPasswordField("Password", password, { password = it }, !busy, send)
        LakbayButton("Sign up", send, Modifier.fillMaxWidth(), ready = ready, loading = busy)
        SwitchLine("Have an account?", "Sign in") { go(AuthScreen.SIGN_IN) }
    }
}

/** The title and notice at the top of the code and password screens, which the design does not draw. */
@Composable
private fun PlainHeader(
    title: String,
    state: AuthState,
) {
    Heading(title, Modifier.statusBarsPadding().padding(top = 64.dp))
    state.notice?.let {
        Text(it, style = LakbayType.body, color = LakbayTheme.colors.textSecondary)
    }
    state.error?.let { AlertBox(it) }
}

@Composable
private fun CodeField(
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    ime: ImeAction,
    onDone: () -> Unit,
) {
    LakbayTextField(
        "Code from the email",
        value,
        onChange,
        enabled = enabled,
        keyboard = KeyboardType.Number,
        ime = ime,
        onDone = onDone,
    )
}

@Composable
private fun EmailCodeScreen(
    state: AuthState,
    busy: Boolean,
    back: () -> Unit,
    submit: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    val ready = FormRules.codeReady(code)
    AuthPage(back) {
        PlainHeader("Enter your code", state)
        CodeField(code, { code = it }, !busy, ImeAction.Done) { if (ready) submit(code) }
        LakbayButton("Confirm", { submit(code) }, Modifier.fillMaxWidth(), ready = ready, loading = busy)
        Text(
            "Code too old? Go back and create the account again to get a new one.",
            style = LakbayType.body,
            color = LakbayTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun ForgotPasswordScreen(
    state: AuthState,
    busy: Boolean,
    back: () -> Unit,
    submit: (String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    val ready = FormRules.emailProblem(email) == null
    AuthPage(back) {
        PlainHeader("Reset password", state)
        Text(
            "Enter your email. We will send you a code to choose a new password.",
            style = LakbayType.body,
            color = LakbayTheme.colors.textSecondary,
        )
        EmailField(email, { email = it }, !busy, ImeAction.Done) { if (ready) submit(email) }
        LakbayButton("Send code", { submit(email) }, Modifier.fillMaxWidth(), ready = ready, loading = busy)
    }
}

@Composable
private fun NewPasswordScreen(
    state: AuthState,
    busy: Boolean,
    back: () -> Unit,
    submit: (String, String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val ready = FormRules.codeReady(code) && FormRules.acceptableNewPassword(password)
    val send = { if (ready) submit(code, password) }
    AuthPage(back) {
        PlainHeader("New password", state)
        CodeField(code, { code = it }, !busy, ImeAction.Next, {})
        NewPasswordField("New password", password, { password = it }, !busy, send)
        LakbayButton("Save password", send, Modifier.fillMaxWidth(), ready = ready, loading = busy)
    }
}
