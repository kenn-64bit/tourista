package ph.lakbay.medals.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LakbayColorScheme =
    lightColorScheme(
        primary = DeepGreen,
        onPrimary = BoneWhite,
        secondary = Moss,
        onSecondary = BoneWhite,
        background = BoneWhite,
        onBackground = DeepGreen,
        surface = BoneWhite,
        onSurface = DeepGreen,
        surfaceVariant = BoneRim,
        onSurfaceVariant = InkBrown,
        outline = Moss,
    )

@Composable
fun LakbayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LakbayColorScheme, content = content)
}
