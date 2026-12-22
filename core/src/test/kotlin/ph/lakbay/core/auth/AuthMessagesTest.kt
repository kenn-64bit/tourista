package ph.lakbay.core.auth

import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.api.ApiError

/** The sentences people read when something fails must point at the real cause. */
class AuthMessagesTest {
    private fun says(
        error: ApiError,
        vararg words: String,
    ) {
        val text = error.plainMessage().lowercase()
        for (word in words) assertTrue("$error should mention '$word': $text", word in text)
    }

    @Test
    fun `a lost connection says so`() = says(ApiError.NETWORK, "connection", "internet")

    @Test
    fun `a wrong code says the code is the problem and how to fix it`() = says(ApiError.WRONG_CODE, "code", "email")

    @Test
    fun `a failed sign-in blames the pair and not just one of them`() =
        says(ApiError.INVALID_CREDENTIALS, "email", "password")

    @Test
    fun `an unconfirmed email asks for the code`() = says(ApiError.EMAIL_NOT_CONFIRMED, "confirm", "code")

    @Test
    fun `a weak password states the minimum`() = says(ApiError.WEAK_PASSWORD, "8")

    @Test
    fun `an unconfigured build says it has no server`() = says(ApiError.NOT_CONFIGURED, "server")

    @Test
    fun `a signed out session asks to sign in again`() = says(ApiError.NOT_SIGNED_IN, "sign in")

    @Test
    fun `the wrong password message does not say whether the email exists`() {
        val text = ApiError.INVALID_CREDENTIALS.plainMessage().lowercase()
        assertTrue(text, "no account" !in text && "not found" !in text && "exist" !in text)
    }
}
