package ph.lakbay.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormRulesTest {
    @Test
    fun namesMustNotBeEmptyOrTooLong() {
        assertEquals("Enter your name", FormRules.nameProblem("   "))
        assertNull(FormRules.nameProblem(" Ana "))
        assertNull(FormRules.nameProblem("a".repeat(AuthFlow.MAX_NAME_LENGTH)))
        assertTrue(FormRules.nameProblem("a".repeat(AuthFlow.MAX_NAME_LENGTH + 1)) != null)
    }

    @Test
    fun eachKindOfBadEmailHasItsOwnMessage() {
        assertEquals("Enter your email", FormRules.emailProblem(""))
        assertEquals("Add the name and @ sign, like name@email.com", FormRules.emailProblem("demo"))
        assertEquals("Add the name and @ sign, like name@email.com", FormRules.emailProblem("@lakbay.test"))
        for (bad in listOf("demo@", "demo@lakbay", "demo@lakbay.t", "a b@lakbay.test", "demo@lakbay..test")) {
            assertEquals(bad, "Finish the address after the @, like name@email.com", FormRules.emailProblem(bad))
        }
        assertNull(FormRules.emailProblem("  demo@lakbay.test  "))
    }

    @Test
    fun aNewPasswordNeedsEightCharactersAndANumber() {
        assertFalse(FormRules.acceptableNewPassword("abcdefgh"))
        assertFalse(FormRules.acceptableNewPassword("abc1234"))
        assertTrue(FormRules.acceptableNewPassword("abcdefg1"))
    }

    @Test
    fun anEmailCodeIsSixToTenDigits() {
        assertTrue(FormRules.codeReady("123 456"))
        assertFalse(FormRules.codeReady("12345"))
        assertFalse(FormRules.codeReady("12345a"))
        assertFalse(FormRules.codeReady("12345678901"))
    }
}
