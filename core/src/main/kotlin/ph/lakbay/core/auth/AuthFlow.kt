package ph.lakbay.core.auth

import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Credentials
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Session

/** The five account screens of spec section 5. */
enum class AuthScreen {
    SIGN_IN,
    CREATE_ACCOUNT,
    EMAIL_CODE,
    FORGOT_PASSWORD,
    NEW_PASSWORD,
}

/**
 * What the account screens show. Passwords are never kept here: the screen holds them only while it is open.
 * [session] is set when sign-in worked, and the app then leaves the account screens.
 */
data class AuthState(
    val screen: AuthScreen = AuthScreen.SIGN_IN,
    val email: String = "",
    val error: String? = null,
    val notice: String? = null,
    val session: Session? = null,
)

/** Plain sentences for each way a call can fail. Nothing here says whether an email has an account. */
fun ApiError.plainMessage(): String =
    when (this) {
        ApiError.NOT_SIGNED_IN -> "You are signed out. Please sign in again."
        ApiError.FORBIDDEN -> "You are not allowed to do that."
        ApiError.NOT_FOUND -> "That could not be found."
        ApiError.INVALID_CREDENTIALS -> "That email and password do not match."
        ApiError.EMAIL_NOT_CONFIRMED -> "Confirm your email first. Enter the code we sent you."
        ApiError.EMAIL_TAKEN -> "That email cannot be used. Try signing in instead."
        ApiError.INVALID_EMAIL -> "Enter a valid email address."
        ApiError.WEAK_PASSWORD -> "Passwords need ${Credentials.MIN_PASSWORD_LENGTH} or more characters."
        ApiError.WRONG_CODE -> "That code is not right, or it has run out. Check the email and try again."
        ApiError.NETWORK -> "No connection. Check your internet and try again."
        ApiError.NOT_CONFIGURED -> "This build is not connected to a server yet."
        ApiError.UNKNOWN -> "Something went wrong. Please try again."
    }

/**
 * The rules of the account screens, apart from how they look. Each call checks what it can on the phone for a
 * friendlier message, asks the server (which repeats every check that matters), and returns the next state.
 * Calls block, so callers run them off the main thread.
 */
class AuthFlow(
    private val api: LakbayApi,
) {
    fun goTo(
        state: AuthState,
        screen: AuthScreen,
        notice: String? = null,
    ): AuthState = state.copy(screen = screen, error = null, notice = notice)

    fun signIn(
        state: AuthState,
        email: String,
        password: String,
    ): AuthState {
        val address = Credentials.normaliseEmail(email)
        val base = state.copy(email = address, error = null, notice = null)
        if (!Credentials.isPlausibleEmail(address)) return base.copy(error = ApiError.INVALID_EMAIL.plainMessage())
        if (password.isEmpty()) return base.copy(error = "Enter your password.")
        return when (val result = api.signIn(address, password)) {
            is ApiResult.Ok -> {
                base.copy(session = result.value)
            }

            is ApiResult.Failure -> {
                if (result.error == ApiError.EMAIL_NOT_CONFIRMED) {
                    base.copy(screen = AuthScreen.EMAIL_CODE, notice = result.error.plainMessage())
                } else {
                    base.copy(error = result.error.plainMessage())
                }
            }
        }
    }

    fun createAccount(
        state: AuthState,
        displayName: String,
        email: String,
        password: String,
        confirmPassword: String,
    ): AuthState {
        val address = Credentials.normaliseEmail(email)
        val name = displayName.trim()
        val base = state.copy(email = address, error = null, notice = null)
        val problem =
            when {
                name.isEmpty() -> "Enter the name to show on your profile."
                name.length > MAX_NAME_LENGTH -> "Names can be up to $MAX_NAME_LENGTH characters."
                !Credentials.isPlausibleEmail(address) -> ApiError.INVALID_EMAIL.plainMessage()
                !Credentials.isAcceptablePassword(password) -> ApiError.WEAK_PASSWORD.plainMessage()
                password != confirmPassword -> "The two passwords are not the same."
                else -> null
            }
        if (problem != null) return base.copy(error = problem)
        return when (val result = api.signUp(address, password, name)) {
            is ApiResult.Ok -> {
                base.copy(screen = AuthScreen.EMAIL_CODE, notice = "We sent a code to $address. Enter it below.")
            }

            is ApiResult.Failure -> {
                base.copy(error = result.error.plainMessage())
            }
        }
    }

    fun confirmEmail(
        state: AuthState,
        code: String,
    ): AuthState {
        val base = state.copy(error = null, notice = null)
        val digits = cleanCode(code) ?: return base.copy(error = BAD_CODE_SHAPE)
        return when (val result = api.confirmEmail(state.email, digits)) {
            is ApiResult.Ok -> base.copy(session = result.value)
            is ApiResult.Failure -> base.copy(error = result.error.plainMessage())
        }
    }

    /** Always moves on to the code screen, so the screen never reveals which emails have an account. */
    fun requestReset(
        state: AuthState,
        email: String,
    ): AuthState {
        val address = Credentials.normaliseEmail(email)
        val base = state.copy(email = address, error = null, notice = null)
        if (!Credentials.isPlausibleEmail(address)) return base.copy(error = ApiError.INVALID_EMAIL.plainMessage())
        return when (val result = api.requestPasswordReset(address)) {
            is ApiResult.Ok -> {
                base.copy(
                    screen = AuthScreen.NEW_PASSWORD,
                    notice = "If $address has an account, we sent it a code. Enter it with a new password.",
                )
            }

            is ApiResult.Failure -> {
                base.copy(error = result.error.plainMessage())
            }
        }
    }

    fun resetPassword(
        state: AuthState,
        code: String,
        newPassword: String,
        confirmPassword: String,
    ): AuthState {
        val base = state.copy(error = null, notice = null)
        val digits = cleanCode(code) ?: return base.copy(error = BAD_CODE_SHAPE)
        val problem =
            when {
                !Credentials.isAcceptablePassword(newPassword) -> ApiError.WEAK_PASSWORD.plainMessage()
                newPassword != confirmPassword -> "The two passwords are not the same."
                else -> null
            }
        if (problem != null) return base.copy(error = problem)
        return when (val result = api.resetPassword(state.email, digits, newPassword)) {
            is ApiResult.Ok -> base.copy(session = result.value)
            is ApiResult.Failure -> base.copy(error = result.error.plainMessage())
        }
    }

    /** Email codes are digits. People paste them with spaces, so those are dropped before checking. */
    private fun cleanCode(code: String): String? {
        val digits = code.filterNot { it.isWhitespace() }
        return digits.takeIf { it.length in CODE_LENGTHS && it.all { c -> c in '0'..'9' } }
    }

    companion object {
        const val MAX_NAME_LENGTH = 40
        private val CODE_LENGTHS = 6..10
        private const val BAD_CODE_SHAPE = "Enter the code from the email. It is made of digits only."
    }
}
