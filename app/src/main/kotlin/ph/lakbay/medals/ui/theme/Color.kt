package ph.lakbay.medals.ui.theme

import androidx.compose.ui.graphics.Color
import ph.lakbay.core.Landmark

/** Satin bone white: every medal edge and the app's paper colour (spec section 4). */
val BoneWhite = Color(0xFFF8F3E8)

/** The darker rim on every medal reverse. */
val BoneRim = Color(0xFFE4DCCB)

/** Dark green the scan animation floods to after the medal's own colour (spec section 5). */
val DeepGreen = Color(0xFF0B2A1E)
val Moss = Color(0xFF2F5F46)
val InkBrown = Color(0xFF4A4036)

/** The medal's field colour, from the catalogue. */
val Landmark.fieldColor: Color get() = Color(0xFF000000.toInt() or fieldColorRgb)
