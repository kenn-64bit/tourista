package ph.lakbay.medals.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ph.lakbay.medals.R

/** One variable font file, cut at each weight the design uses. */
@OptIn(ExperimentalTextApi::class)
private fun family(
    resource: Int,
    vararg weights: FontWeight,
) = FontFamily(
    weights.map { Font(resource, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight))) },
)

val Jost = family(R.font.jost, FontWeight.SemiBold)
val Roboto = family(R.font.roboto, FontWeight.Normal, FontWeight.Medium, FontWeight.Bold)
val SourceSerif = family(R.font.source_serif_4, FontWeight.Normal)

private fun style(
    font: FontFamily,
    weight: FontWeight,
    size: Int,
    line: Int,
    spacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = font,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing,
    // The text sits in the middle of its line, as in the design pictures.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private fun heading(
    size: Int,
    line: Int,
    spacing: TextUnit = 0.sp,
) = style(Jost, FontWeight.SemiBold, size, line, spacing)

private fun text(
    weight: FontWeight,
    size: Int,
    line: Int,
) = style(Roboto, weight, size, line)

/** The type tokens of design section 2.2. */
object LakbayType {
    val display = heading(118, 130, (-0.02).em)
    val heroLarge = heading(72, 84, (-0.02).em)
    val heroSmall = heading(58, 66, (-0.02).em)
    val titleXl = heading(34, 40)
    val titleLg = heading(32, 37)
    val titleMd = heading(24, 29)
    val titleSm = heading(20, 26)
    val lead = text(FontWeight.Normal, 17, 25)
    val bubble = heading(21, 26)
    val body = text(FontWeight.Normal, 16, 24)
    val label = text(FontWeight.Medium, 16, 22)
    val fieldLabel = text(FontWeight.Bold, 16, 24)
    val bodySmall = text(FontWeight.Normal, 15, 22)
    val error = text(FontWeight.Medium, 15, 20)
    val caption = text(FontWeight.Normal, 14, 20)
    val nav = text(FontWeight.Medium, 13, 18)
    val article = style(SourceSerif, FontWeight.Normal, 19, 31)
}
