package ph.lakbay.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.Fix
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Catalogue
import ph.lakbay.core.api.ClaimResponse
import ph.lakbay.core.api.LakbayApi
import ph.lakbay.core.api.Profile
import ph.lakbay.core.api.Session
import ph.lakbay.core.api.SignUpOutcome
import ph.lakbay.core.api.StationSetup

/** Records the calls the account screens make, and answers with whatever the test sets up. */
private class FakeApi : LakbayApi {
    val calls = mutableListOf<String>()
    var signInResult: ApiResult<Session> = ApiResult.Failure(ApiError.INVALID_CREDENTIALS)
    var signUpResult: ApiResult<SignUpOutcome> = ApiResult.Ok(SignUpOutcome.NEEDS_EMAIL_CODE)
    var confirmResult: ApiResult<Session> = ApiResult.Failure(ApiError.WRONG_CODE)
    var resetRequestResult: ApiResult<Unit> = ApiResult.Ok(Unit)
    var resetResult: ApiResult<Session> = ApiResult.Failure(ApiError.WRONG_CODE)

    override fun currentSession(): Session? = null

    override fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): ApiResult<SignUpOutcome> {
        calls += "signUp($email,$password,$displayName)"
        return signUpResult
    }

    override fun confirmEmail(
        email: String,
        code: String,
    ): ApiResult<Session> {
        calls += "confirmEmail($email,$code)"
        return confirmResult
    }

    override fun signIn(
        email: String,
        password: String,
    ): ApiResult<Session> {
        calls += "signIn($email,$password)"
        return signInResult
    }

    override fun requestPasswordReset(email: String): ApiResult<Unit> {
        calls += "requestPasswordReset($email)"
        return resetRequestResult
    }

    override fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): ApiResult<Session> {
        calls += "resetPassword($email,$code,$newPassword)"
        return resetResult
    }

    override fun signOut() = error("not used")

    override fun deleteAccount(): ApiResult<Unit> = error("not used")

    override fun profile(): ApiResult<Profile> = error("not used")

    override fun catalogue(): ApiResult<Catalogue> = error("not used")

    override fun claimMedal(
        payload: String,
        fix: Fix?,
    ): ApiResult<ClaimResponse> = error("not used")

    override fun setRegionEnabled(
        regionId: String,
        on: Boolean,
    ): ApiResult<Unit> = error("not used")

    override fun setLandmarkEnabled(
        landmarkId: String,
        on: Boolean,
    ): ApiResult<Unit> = error("not used")

    override fun createStation(
        landmarkId: String,
        printed: Boolean,
    ): ApiResult<StationSetup> = error("not used")

    override fun revokeStations(landmarkId: String): ApiResult<Int> = error("not used")

    override fun serverTimeMillis(): ApiResult<Long> = error("not used")
}

class AuthFlowTest {
    private val api = FakeApi()
    private val flow = AuthFlow(api)
    private val me = Session("user-1", "ana@example.com")

    // ---- sign in

    @Test
    fun `sign in with a good account ends with a session and no error`() {
        api.signInResult = ApiResult.Ok(me)
        val next = flow.signIn(AuthState(), "  Ana@Example.com ", "hunter2hunter2")
        assertEquals(me, next.session)
        assertNull(next.error)
        assertEquals(listOf("signIn(ana@example.com,hunter2hunter2)"), api.calls)
    }

    @Test
    fun `sign in never changes or trims the password`() {
        api.signInResult = ApiResult.Ok(me)
        flow.signIn(AuthState(), "ana@example.com", " pass word ")
        assertEquals(listOf("signIn(ana@example.com, pass word )"), api.calls)
    }

    @Test
    fun `sign in with a bad email or empty password does not call the server`() {
        assertEquals(ApiError.INVALID_EMAIL.plainMessage(), flow.signIn(AuthState(), "nope", "x").error)
        assertEquals("Enter your password.", flow.signIn(AuthState(), "ana@example.com", "").error)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `wrong password shows the server message and stays on the screen`() {
        val next = flow.signIn(AuthState(), "ana@example.com", "wrongwrong")
        assertEquals(ApiError.INVALID_CREDENTIALS.plainMessage(), next.error)
        assertEquals(AuthScreen.SIGN_IN, next.screen)
        assertNull(next.session)
    }

    @Test
    fun `an unconfirmed account is sent to the code screen with the email kept`() {
        api.signInResult = ApiResult.Failure(ApiError.EMAIL_NOT_CONFIRMED)
        val next = flow.signIn(AuthState(), "Ana@example.com", "password123")
        assertEquals(AuthScreen.EMAIL_CODE, next.screen)
        assertEquals("ana@example.com", next.email)
        assertNull(next.error)
        assertNotNull(next.notice)
        assertNull(next.session)
    }

    @Test
    fun `an old error disappears on the next attempt`() {
        val failed = flow.signIn(AuthState(), "ana@example.com", "wrongwrong")
        assertNotNull(failed.error)
        api.signInResult = ApiResult.Ok(me)
        assertNull(flow.signIn(failed, "ana@example.com", "rightright").error)
    }

    // ---- create account

    @Test
    fun `create account sends the trimmed name and a lower case email, then asks for the code`() {
        val next = flow.createAccount(AuthState(), "  Ana  ", " Ana@Example.com", "password123", "password123")
        assertEquals(AuthScreen.EMAIL_CODE, next.screen)
        assertEquals("ana@example.com", next.email)
        assertNull(next.error)
        assertEquals(listOf("signUp(ana@example.com,password123,Ana)"), api.calls)
    }

    @Test
    fun `create account checks each field before calling the server`() {
        fun attempt(
            name: String = "Ana",
            email: String = "ana@example.com",
            pw: String = "password123",
            again: String = pw,
        ) = flow.createAccount(AuthState(), name, email, pw, again)
        assertEquals("Enter the name to show on your profile.", attempt(name = "   ").error)
        assertEquals("Names can be up to 40 characters.", attempt(name = "a".repeat(41)).error)
        assertEquals(ApiError.INVALID_EMAIL.plainMessage(), attempt(email = "ana@").error)
        assertEquals(ApiError.WEAK_PASSWORD.plainMessage(), attempt(pw = "1234567").error)
        assertEquals("The two passwords are not the same.", attempt(again = "password124").error)
        assertTrue(api.calls.isEmpty())
        assertEquals(AuthScreen.CREATE_ACCOUNT, flow.goTo(AuthState(), AuthScreen.CREATE_ACCOUNT).screen)
    }

    @Test
    fun `a name of exactly 40 characters and a password of exactly 8 are accepted`() {
        val next = flow.createAccount(AuthState(), "a".repeat(40), "ana@example.com", "12345678", "12345678")
        assertEquals(AuthScreen.EMAIL_CODE, next.screen)
    }

    @Test
    fun `create account stays put when the server refuses`() {
        api.signUpResult = ApiResult.Failure(ApiError.NETWORK)
        val next =
            flow.createAccount(
                AuthState(screen = AuthScreen.CREATE_ACCOUNT),
                "Ana",
                "ana@example.com",
                "password123",
                "password123",
            )
        assertEquals(AuthScreen.CREATE_ACCOUNT, next.screen)
        assertEquals(ApiError.NETWORK.plainMessage(), next.error)
    }

    // ---- email code

    @Test
    fun `a good email code signs in`() {
        api.confirmResult = ApiResult.Ok(me)
        val state = AuthState(screen = AuthScreen.EMAIL_CODE, email = "ana@example.com")
        val next = flow.confirmEmail(state, " 123 456 ")
        assertEquals(me, next.session)
        assertEquals(listOf("confirmEmail(ana@example.com,123456)"), api.calls)
    }

    @Test
    fun `codes that are not digits or the wrong length never reach the server`() {
        val state = AuthState(screen = AuthScreen.EMAIL_CODE, email = "ana@example.com")
        for (bad in listOf("", "12345", "12345678901", "12345a", "١٢٣٤٥٦", "12-456")) {
            val next = flow.confirmEmail(state, bad)
            assertNotNull("code '$bad' should be refused", next.error)
            assertNull(next.session)
        }
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `codes of 6 and 10 digits are passed on`() {
        val state = AuthState(screen = AuthScreen.EMAIL_CODE, email = "ana@example.com")
        flow.confirmEmail(state, "123456")
        flow.confirmEmail(state, "1234567890")
        assertEquals(2, api.calls.size)
    }

    @Test
    fun `a wrong email code shows the message and keeps the screen and email`() {
        val state = AuthState(screen = AuthScreen.EMAIL_CODE, email = "ana@example.com")
        val next = flow.confirmEmail(state, "000000")
        assertEquals(ApiError.WRONG_CODE.plainMessage(), next.error)
        assertEquals(AuthScreen.EMAIL_CODE, next.screen)
        assertEquals("ana@example.com", next.email)
    }

    // ---- forgot and new password

    @Test
    fun `forgot password moves on to the new password screen`() {
        val next = flow.requestReset(AuthState(screen = AuthScreen.FORGOT_PASSWORD), " Ana@Example.com ")
        assertEquals(AuthScreen.NEW_PASSWORD, next.screen)
        assertEquals("ana@example.com", next.email)
        assertEquals(listOf("requestPasswordReset(ana@example.com)"), api.calls)
    }

    @Test
    fun `forgot password words do not say whether the email has an account`() {
        val notice = flow.requestReset(AuthState(), "ana@example.com").notice.orEmpty()
        assertTrue(notice, notice.startsWith("If "))
    }

    @Test
    fun `forgot password refuses a bad email without calling the server`() {
        val next = flow.requestReset(AuthState(screen = AuthScreen.FORGOT_PASSWORD), "ana")
        assertEquals(ApiError.INVALID_EMAIL.plainMessage(), next.error)
        assertEquals(AuthScreen.FORGOT_PASSWORD, next.screen)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `a good reset signs in with the new password`() {
        api.resetResult = ApiResult.Ok(me)
        val state = AuthState(screen = AuthScreen.NEW_PASSWORD, email = "ana@example.com")
        val next = flow.resetPassword(state, "123456", "brandnewpass", "brandnewpass")
        assertEquals(me, next.session)
        assertEquals(listOf("resetPassword(ana@example.com,123456,brandnewpass)"), api.calls)
    }

    @Test
    fun `reset checks the code and both passwords before calling the server`() {
        val state = AuthState(screen = AuthScreen.NEW_PASSWORD, email = "ana@example.com")
        assertNotNull(flow.resetPassword(state, "abc", "brandnewpass", "brandnewpass").error)
        assertEquals(
            ApiError.WEAK_PASSWORD.plainMessage(),
            flow.resetPassword(state, "123456", "short", "short").error,
        )
        assertEquals(
            "The two passwords are not the same.",
            flow.resetPassword(state, "123456", "brandnewpass", "brandnewpasx").error,
        )
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `a wrong reset code keeps the screen and the email`() {
        val state = AuthState(screen = AuthScreen.NEW_PASSWORD, email = "ana@example.com")
        val next = flow.resetPassword(state, "000000", "brandnewpass", "brandnewpass")
        assertEquals(ApiError.WRONG_CODE.plainMessage(), next.error)
        assertEquals(AuthScreen.NEW_PASSWORD, next.screen)
        assertEquals("ana@example.com", next.email)
    }

    // ---- messages and state

    @Test
    fun `every error has a sentence that is not empty and never shows a raw name`() {
        for (error in ApiError.entries) {
            val text = error.plainMessage()
            assertTrue("$error", text.length > 10)
            assertFalse("$error", text.contains(error.name))
            assertTrue("$error", text.endsWith("."))
        }
    }

    @Test
    fun `going to another screen clears the error and sets only the notice given`() {
        val failed = AuthState(error = "x", notice = "y", email = "ana@example.com")
        val next = flow.goTo(failed, AuthScreen.FORGOT_PASSWORD)
        assertNull(next.error)
        assertNull(next.notice)
        assertEquals("ana@example.com", next.email)
        assertEquals("hello", flow.goTo(failed, AuthScreen.SIGN_IN, "hello").notice)
    }

    @Test
    fun `the state never holds a password`() {
        val fields = AuthState::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(fields.toString(), fields.none { "pass" in it || "secret" in it })
    }
}
