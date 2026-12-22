package ph.lakbay.station.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Satin bone white and deep green, shared with the visitor app's look. */
val BoneWhite = Color(0xFFF8F3E8)
val DeepGreen = Color(0xFF0B2A1E)

private val StationColorScheme =
    lightColorScheme(
        primary = DeepGreen,
        onPrimary = BoneWhite,
        background = BoneWhite,
        onBackground = DeepGreen,
        surface = BoneWhite,
        onSurface = DeepGreen,
    )

@Composable
fun StationTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StationColorScheme, content = content)
}
