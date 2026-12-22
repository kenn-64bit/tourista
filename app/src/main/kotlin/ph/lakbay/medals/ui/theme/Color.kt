package ph.lakbay.medals.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import ph.lakbay.core.Landmark

/** The design's palette (design section 2.1). Screens use the roles in [LakbayColors], never these. */
private object Palette {
    val Indigo = Color(0xFF3B3978)
    val Violet = Color(0xFF8378AD)
    val Mauve = Color(0xFFB1A1C9)
    val Lavender = Color(0xFFD3D6F6)
    val Pink = Color(0xFFF7BFE0)
    val White = Color(0xFFFFFFFE)
    val Bone = Color(0xFFF9F6EE)
    val Jet = Color(0xFF030303)
    val LavenderTint = Color(0xFFE7E8FA)
    val DeepIndigo = Color(0xFF26244C)
}

/** One button look (design section 5.1): a three-stop gradient with a line of light, a dark line and a shadow. */
@Immutable
data class ButtonPaint(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val text: Color,
    val border: Color? = null,
    val lightLine: Color? = null,
    val darkLine: Color? = null,
    val shadow: Color? = null,
    val shadowBlur: Float = 4f,
)

/** The colors the live map is drawn with. */
@Immutable
data class MapColors(
    val land: Color,
    val water: Color,
    val road: Color,
    val roadMinor: Color,
    val boundary: Color,
    val label: Color,
    val labelHalo: Color,
)

/** The color roles of design section 2.1, one set per mode. */
@Immutable
data class LakbayColors(
    val isDark: Boolean,
    val background: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textLink: Color,
    val textError: Color,
    val errorBackground: Color,
    val borderError: Color,
    val errorRing: Color?,
    val textDanger: Color,
    val surfaceCard: Color,
    val textOnCard: Color,
    val textOnCardSecondary: Color,
    val surfaceField: Color,
    val textOnField: Color,
    val borderField: Color,
    val surfaceControl: Color,
    val borderControl: Color,
    val borderMarker: Color,
    val alertBackground: Color,
    val textOnAlert: Color,
    val accent: Color,
    val textOnAccent: Color,
    val tabIndicator: Color,
    val slotEmpty: Color,
    val slotLine: Color,
    val skeleton: Color,
    val divider: Color,
    val scrim: Color,
    val sheetEdge: Color?,
    val toastBackground: Color,
    val toastText: Color,
    val toastAction: Color,
    val bubble: Color,
    val bubbleText: Color,
    val buttonMain: ButtonPaint,
    val buttonSecond: ButtonPaint,
    val buttonNeutral: ButtonPaint,
    val buttonDelete: ButtonPaint,
    val buttonNotReady: ButtonPaint,
    val map: MapColors,
)

private val White = Color(0xFFFFFFFF)
private val PinkShade = Color(0xFF6E1E50)

private val PinkButton =
    ButtonPaint(
        top = Color(0xFFFEE6F4),
        middle = Color(0xFFF9CFE7),
        bottom = Color(0xFFF0ADD4),
        text = Palette.Jet,
        lightLine = White.copy(alpha = 0.95f),
        darkLine = PinkShade.copy(alpha = 0.42f),
        shadow = Palette.Pink.copy(alpha = 0.2f),
        shadowBlur = 5f,
    )

/** The pins and group markers are the same in both modes (design section 5.7). */
object PinColors {
    val group = Palette.Indigo
    val groupText = Palette.White
    val groupRing = Palette.White
    val selectedRing = Palette.Pink
}

/** The scanner is jet in both modes (design section 6.6), and the reveal flashes white. */
object FixedColors {
    val scanner = Palette.Jet
    val onScanner = Palette.White
    val flash = Palette.White
    val loadingPill = Palette.Indigo
    val onLoadingPill = Palette.White
}

val LightColors =
    LakbayColors(
        isDark = false,
        background = Palette.Bone,
        textPrimary = Palette.Jet,
        textSecondary = Palette.Indigo,
        textLink = Palette.Indigo,
        textError = Palette.Jet,
        errorBackground = Palette.Pink,
        borderError = Palette.Jet,
        errorRing = Palette.Pink,
        textDanger = Palette.Jet,
        surfaceCard = Palette.Lavender,
        textOnCard = Palette.Jet,
        textOnCardSecondary = Palette.Indigo,
        surfaceField = Palette.LavenderTint,
        textOnField = Palette.Jet,
        borderField = Palette.Indigo,
        surfaceControl = Palette.White,
        borderControl = Palette.Indigo,
        borderMarker = Palette.Violet,
        alertBackground = Palette.Pink,
        textOnAlert = Palette.Jet,
        accent = Palette.Pink,
        textOnAccent = Palette.Jet,
        tabIndicator = Palette.Indigo,
        slotEmpty = Palette.Lavender,
        slotLine = Palette.Violet,
        skeleton = Palette.Lavender,
        divider = Palette.Indigo.copy(alpha = 0.24f),
        scrim = Palette.Jet.copy(alpha = 0.64f),
        sheetEdge = null,
        toastBackground = Palette.Indigo,
        toastText = Palette.White,
        toastAction = Palette.Pink,
        bubble = Palette.Indigo,
        bubbleText = Palette.White,
        buttonMain =
            ButtonPaint(
                top = Color(0xFF5A56A6),
                middle = Color(0xFF454190),
                bottom = Palette.Indigo,
                text = Palette.White,
                lightLine = White.copy(alpha = 0.38f),
                darkLine = Palette.Jet.copy(alpha = 0.34f),
                shadow = Palette.Indigo.copy(alpha = 0.32f),
            ),
        buttonSecond =
            ButtonPaint(
                top = Palette.White,
                middle = Color(0xFFECEDFB),
                bottom = Color(0xFFD9DCF7),
                text = Palette.Indigo,
                border = Palette.Violet,
                lightLine = Palette.White,
                darkLine = Palette.Indigo.copy(alpha = 0.28f),
                shadow = Palette.Indigo.copy(alpha = 0.18f),
            ),
        buttonNeutral =
            ButtonPaint(
                top = Palette.White,
                middle = Color(0xFFF7F7FD),
                bottom = Color(0xFFEAEBFA),
                text = Palette.Jet,
                border = Palette.Indigo,
                lightLine = Palette.White,
                darkLine = Palette.Indigo.copy(alpha = 0.22f),
                shadow = Palette.Indigo.copy(alpha = 0.2f),
            ),
        buttonDelete =
            ButtonPaint(
                top = Color(0xFFFDDFF0),
                middle = Color(0xFFF9CBE5),
                bottom = Color(0xFFF1AFD5),
                text = Palette.Jet,
                lightLine = White.copy(alpha = 0.9f),
                darkLine = PinkShade.copy(alpha = 0.34f),
                shadow = PinkShade.copy(alpha = 0.24f),
            ),
        buttonNotReady =
            ButtonPaint(
                top = Color(0xFFE4E5F5),
                middle = Color(0xFFE4E5F5),
                bottom = Color(0xFFE4E5F5),
                text = Palette.Indigo,
            ),
        map =
            MapColors(
                land = Palette.Bone,
                water = Palette.Lavender,
                road = Palette.Mauve.copy(alpha = 0.55f),
                roadMinor = Palette.Mauve.copy(alpha = 0.3f),
                boundary = Palette.Violet,
                label = Palette.Jet,
                labelHalo = Palette.Bone,
            ),
    )

val DarkColors =
    LakbayColors(
        isDark = true,
        background = Palette.Jet,
        textPrimary = Palette.White,
        textSecondary = Palette.Mauve,
        textLink = Palette.Lavender,
        textError = Palette.Jet,
        errorBackground = Palette.Pink,
        borderError = Palette.Pink,
        errorRing = null,
        textDanger = Palette.Pink,
        surfaceCard = Palette.Indigo,
        textOnCard = Palette.White,
        textOnCardSecondary = Palette.Lavender,
        surfaceField = Palette.DeepIndigo,
        textOnField = Palette.White,
        borderField = Palette.Lavender,
        surfaceControl = Palette.Jet,
        borderControl = Palette.Lavender,
        borderMarker = Palette.Violet,
        alertBackground = Palette.Pink,
        textOnAlert = Palette.Jet,
        accent = Palette.Pink,
        textOnAccent = Palette.Jet,
        tabIndicator = Palette.Pink,
        slotEmpty = Palette.Jet,
        slotLine = Palette.Violet,
        skeleton = Palette.Indigo,
        divider = Palette.Lavender.copy(alpha = 0.26f),
        scrim = Palette.Jet.copy(alpha = 0.64f),
        sheetEdge = Palette.Violet,
        toastBackground = Palette.Lavender,
        toastText = Palette.Jet,
        toastAction = Palette.Indigo,
        bubble = Palette.Indigo,
        bubbleText = Palette.White,
        buttonMain = PinkButton,
        buttonSecond =
            ButtonPaint(
                top = Color(0xFF524E9C),
                middle = Color(0xFF423F87),
                bottom = Color(0xFF343269),
                text = Palette.White,
                lightLine = White.copy(alpha = 0.34f),
                darkLine = Palette.Jet.copy(alpha = 0.45f),
                shadow = Palette.Jet.copy(alpha = 0.6f),
            ),
        buttonNeutral =
            ButtonPaint(
                top = Color(0xFF2E2C58),
                middle = Color(0xFF1F1E3C),
                bottom = Color(0xFF151429),
                text = Palette.White,
                border = Palette.Mauve,
                lightLine = White.copy(alpha = 0.26f),
                darkLine = Palette.Jet.copy(alpha = 0.6f),
                shadow = Palette.Jet.copy(alpha = 0.6f),
            ),
        buttonDelete = PinkButton,
        buttonNotReady =
            ButtonPaint(
                top = Color(0xFF1E1D3C),
                middle = Color(0xFF1E1D3C),
                bottom = Color(0xFF1E1D3C),
                text = Palette.Mauve,
            ),
        map =
            MapColors(
                land = Palette.Jet,
                water = Palette.Indigo,
                road = Palette.Violet.copy(alpha = 0.45f),
                roadMinor = Palette.Violet.copy(alpha = 0.22f),
                boundary = Palette.Violet,
                label = Palette.White,
                labelHalo = Palette.Jet,
            ),
    )

/** The medal's field colour, from the catalogue. */
val Landmark.fieldColor: Color get() = Color(0xFF000000.toInt() or fieldColorRgb)
