package ph.lakbay.medals.ui.theme

import android.app.Activity
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ph.lakbay.medals.LakbayApp
import ph.lakbay.medals.ui.components.PressIndication

private val LocalLakbayColors = staticCompositionLocalOf { LightColors }

private val LocalBarsOverDark = staticCompositionLocalOf { mutableStateOf(false) }

/** For a screen that is dark in both modes (the scanner): the system bar icons stay light while it is shown. */
@Composable
fun LightSystemBarIcons() {
    val overDark = LocalBarsOverDark.current
    DisposableEffect(overDark) {
        overDark.value = true
        onDispose { overDark.value = false }
    }
}

/** The color roles of the mode on screen. */
object LakbayTheme {
    val colors: LakbayColors
        @Composable get() = LocalLakbayColors.current
}

/**
 * Material components still in use take their colors from the same roles, so none of Material's own defaults
 * (purple, tinted surfaces) can show.
 */
private fun materialColors(c: LakbayColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.buttonMain.middle,
        onPrimary = c.buttonMain.text,
        primaryContainer = c.surfaceCard,
        onPrimaryContainer = c.textOnCard,
        inversePrimary = c.textLink,
        secondary = c.textSecondary,
        onSecondary = c.background,
        secondaryContainer = c.surfaceCard,
        onSecondaryContainer = c.textOnCard,
        tertiary = c.textLink,
        onTertiary = c.background,
        tertiaryContainer = c.surfaceCard,
        onTertiaryContainer = c.textOnCard,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.background,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceField,
        onSurfaceVariant = c.textSecondary,
        surfaceTint = Color.Transparent,
        inverseSurface = c.toastBackground,
        inverseOnSurface = c.toastText,
        error = c.textDanger,
        onError = c.background,
        errorContainer = c.errorBackground,
        onErrorContainer = c.textError,
        outline = c.borderField,
        outlineVariant = c.divider,
        scrim = c.scrim,
        surfaceBright = c.background,
        surfaceDim = c.background,
        surfaceContainer = c.background,
        surfaceContainerHigh = c.background,
        surfaceContainerHighest = c.surfaceField,
        surfaceContainerLow = c.background,
        surfaceContainerLowest = c.background,
    )
}

private val MaterialType =
    Typography(
        displayLarge = LakbayType.heroLarge,
        displayMedium = LakbayType.heroSmall,
        displaySmall = LakbayType.titleXl,
        headlineLarge = LakbayType.titleXl,
        headlineMedium = LakbayType.titleLg,
        headlineSmall = LakbayType.titleMd,
        titleLarge = LakbayType.titleMd,
        titleMedium = LakbayType.titleSm,
        titleSmall = LakbayType.fieldLabel,
        bodyLarge = LakbayType.body,
        bodyMedium = LakbayType.bodySmall,
        bodySmall = LakbayType.caption,
        labelLarge = LakbayType.label,
        labelMedium = LakbayType.nav,
        labelSmall = LakbayType.nav,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LakbayTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val appearance = (context.applicationContext as LakbayApp).appearance
    val dark =
        when (appearance.mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val colors = if (dark) DarkColors else LightColors

    // Status and navigation bar icons are dark on bone and light on jet or on the scanner.
    val overDark = remember { mutableStateOf(false) }
    val darkIcons = !dark && !overDark.value
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
    }

    CompositionLocalProvider(LocalLakbayColors provides colors, LocalBarsOverDark provides overDark) {
        MaterialTheme(colorScheme = materialColors(colors), typography = MaterialType) {
            CompositionLocalProvider(
                LocalRippleConfiguration provides null,
                LocalIndication provides PressIndication,
                content = content,
            )
        }
    }
}
