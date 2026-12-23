package ph.lakbay.medals

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.medals.ui.theme.ButtonPaint
import ph.lakbay.medals.ui.theme.DarkColors
import ph.lakbay.medals.ui.theme.LakbayColors
import ph.lakbay.medals.ui.theme.LightColors

/** Design sections 0.2 (two backgrounds only) and 6.8 (text contrast of at least 4.5 to 1). */
class ThemeColorsTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return maxOf(x, y) / minOf(x, y)
    }

    private fun textPairs(c: LakbayColors) =
        mapOf(
            "primary" to (c.textPrimary to c.background),
            "secondary" to (c.textSecondary to c.background),
            "link" to (c.textLink to c.background),
            "danger" to (c.textDanger to c.background),
            "on card" to (c.textOnCard to c.surfaceCard),
            "on card secondary" to (c.textOnCardSecondary to c.surfaceCard),
            "on field" to (c.textOnField to c.surfaceField),
            "error bar" to (c.textError to c.errorBackground),
            "alert" to (c.textOnAlert to c.alertBackground),
            "accent" to (c.textOnAccent to c.accent),
            "toast" to (c.toastText to c.toastBackground),
            "toast action" to (c.toastAction to c.toastBackground),
        )

    private fun buttons(c: LakbayColors): List<ButtonPaint> =
        listOf(c.buttonMain, c.buttonSecond, c.buttonNeutral, c.buttonDelete, c.buttonNotReady)

    @Test
    fun theBackgroundsAreBoneAndJet() {
        assertEquals(Color(0xFFF9F6EE), LightColors.background)
        assertEquals(Color(0xFF030303), DarkColors.background)
    }

    @Test
    fun textReadsAgainstItsBackgroundInBothModes() {
        for (colors in listOf(LightColors, DarkColors)) {
            for ((name, pair) in textPairs(colors)) {
                val ratio = contrast(pair.first, pair.second)
                assertTrue("$name, dark=${colors.isDark}: $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun buttonTextReadsOnEveryStopOfItsGradient() {
        for (colors in listOf(LightColors, DarkColors)) {
            for (paint in buttons(colors)) {
                for (stop in listOf(paint.top, paint.middle, paint.bottom)) {
                    val ratio = contrast(paint.text, stop)
                    assertTrue("dark=${colors.isDark} $paint: $ratio", ratio >= 4.5f)
                }
            }
        }
    }
}
