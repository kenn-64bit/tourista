package ph.lakbay.core.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmNameTest {
    @Test
    fun capitalsAndOuterSpacesDoNotMatter() {
        assertTrue(FormRules.sameName("  ana REYES ", "Ana Reyes"))
    }

    @Test
    fun anyOtherDifferenceDoes() {
        assertFalse(FormRules.sameName("Ana Rey", "Ana Reyes"))
        assertFalse(FormRules.sameName("", ""))
    }
}
