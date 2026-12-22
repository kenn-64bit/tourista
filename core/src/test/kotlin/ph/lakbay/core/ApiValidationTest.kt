package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.api.ApiError
import ph.lakbay.core.api.ApiResult
import ph.lakbay.core.api.Clock
import ph.lakbay.core.api.Credentials
import ph.lakbay.core.api.getOrNull

class ApiValidationTest {
    @Test
    fun passwordsNeedEightOrMoreCharacters() {
        assertFalse(Credentials.isAcceptablePassword(""))
        assertFalse(Credentials.isAcceptablePassword("1234567"))
        assertTrue(Credentials.isAcceptablePassword("12345678"))
        assertTrue(Credentials.isAcceptablePassword("a much longer pass phrase"))
    }

    @Test
    fun plausibleEmails() {
        listOf("a@b.co", "first.last@mail.example.ph", " pad@example.com ").forEach {
            assertTrue(it, Credentials.isPlausibleEmail(it))
        }
        listOf("", "plain", "a@b", "a@@b.co", "a b@c.co", "@b.co", "a@.co", "a@b..co", "a@b.").forEach {
            assertFalse(it, Credentials.isPlausibleEmail(it))
        }
    }

    @Test
    fun emailsAreComparedWithoutCaseOrPadding() {
        assertEquals("a@b.co", Credentials.normaliseEmail("  A@B.Co "))
    }

    @Test
    fun resultsCarryAValueOrAnError() {
        assertEquals(5, ApiResult.Ok(5).getOrNull())
        assertNull(ApiResult.Failure(ApiError.NETWORK).getOrNull())
    }

    @Test
    fun clockCanBeFaked() {
        assertEquals(42L, Clock { 42L }.nowMillis())
        assertTrue(Clock.System.nowMillis() > 1_700_000_000_000L)
    }
}
