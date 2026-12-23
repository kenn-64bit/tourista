package ph.lakbay.medals.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.MedalShape
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.SvgArt
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType

/** How far the design's screen must move on this phone: it keeps 44 for the status bar (design section 1). */
@Composable
fun statusShift(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() - 44.dp

/** The share of the 1024 px medal files that the medal itself fills, across. */
private const val ROUND_FILL = 1006f / 1024f
private const val HEXAGON_FILL = 904f / 1024f

/** A project medal whose visible width is [width], with its visible top left corner at [x], [y], tilted by [angle]. */
@Composable
private fun PlacedMedal(
    landmarkId: String,
    width: Dp,
    x: Dp,
    y: Dp,
    angle: Float,
) {
    val landmark = LandmarkCatalogue.byId(landmarkId) ?: return
    val round = landmark.shape == MedalShape.ROUND
    val image = width / if (round) ROUND_FILL else HEXAGON_FILL
    val height = if (round) width else width * (111f / 100f)
    MedalImage(
        landmarkId,
        Modifier
            .offset(x - (image - width) / 2, y - (image - height) / 2)
            .requiredSize(image)
            .rotate(angle),
        maxPx = 512,
    )
}

private fun visibleWidth(
    landmarkId: String,
    round: Dp,
    hexagon: Dp,
) = if (LandmarkCatalogue.byId(landmarkId)?.shape == MedalShape.ROUND) round else hexagon

/** The speech bubble beside the mascot, with a small tail at its bottom left. */
@Composable
private fun Bubble(
    text: String,
    modifier: Modifier,
    large: Boolean = false,
) {
    val colors = LakbayTheme.colors
    Box(modifier.rotate(-6f)) {
        Canvas(Modifier.offset(10.dp, 30.dp).size(16.dp, 14.dp)) {
            val tail =
                Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width * 0.2f, 0f)
                    lineTo(size.width, 0f)
                    close()
                }
            drawPath(tail, colors.bubble)
        }
        Box(
            Modifier.height(if (large) 42.dp else 38.dp).background(colors.bubble, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                Modifier.padding(horizontal = 16.dp),
                style = if (large) LakbayType.titleMd else LakbayType.bubble,
                color = colors.bubbleText,
            )
        }
    }
}

private val MASCOT_ASPECT = 126f / 98f

/**
 * The picture at the top of sign in and sign up (design section 5.13): the title, two medals running off the
 * sides and the mascot standing on the bottom edge. [height] is measured on the design's screen.
 */
@Composable
fun AuthHero(
    title: String,
    height: Dp,
    large: Boolean,
    left: String,
    right: String,
    greeting: String,
    withMap: Boolean,
) {
    val shift = statusShift()
    val dark = LakbayTheme.colors.isDark
    BoxWithConstraints(Modifier.fillMaxWidth().height(height + shift).clipToBounds()) {
        val screen = maxWidth
        Box(Modifier.offset(y = shift).fillMaxWidth().height(height)) {
            Heading(
                title,
                Modifier.align(Alignment.TopCenter).offset(y = 38.dp),
                style = if (large) LakbayType.heroLarge else LakbayType.heroSmall,
            )
            val top = height - if (large) 172.dp else 128.dp
            val round = if (large) 196.dp else 168.dp
            val hexagon = if (large) 178.dp else 152.dp
            PlacedMedal(left, visibleWidth(left, round, hexagon), (-54).dp, top, -8f)
            val rightWidth = visibleWidth(right, round, hexagon)
            val bleed = if (rightWidth == round) 54.dp else 20.dp
            PlacedMedal(right, rightWidth, screen + bleed - rightWidth, top + 14.dp, 8f)
            val scale = if (large) 1.3f else 1f
            val art = "mascot/mascot-${if (withMap) "with-map-" else ""}${if (dark) "dark" else "light"}"
            val mascot = (if (withMap) 126.dp else 98.dp) * scale
            val tall = 98.dp * scale * MASCOT_ASPECT
            SvgArt(art, mascot, Modifier.offset(screen / 2 - 49.dp * scale, height - 3.dp - tall))
            Bubble(greeting, Modifier.offset(screen / 2 + 31.dp, height - if (large) 208.dp else 146.dp))
        }
    }
}

private val ROUTE =
    listOf(
        "M100 250 C160 200 235 205 232 252 C229 290 178 282 190 246 C205 205 262 215 300 262",
        "M282 330 C240 350 150 330 130 350",
        "M118 500 C150 540 200 515 218 490",
        "M240 482 C262 470 270 460 290 456",
    )

/** The welcome picture: the wordmark, four medals on a dotted route and the mascot, 580 high. */
@Composable
fun WelcomeHero() {
    val shift = statusShift()
    val colors = LakbayTheme.colors
    BoxWithConstraints(Modifier.fillMaxWidth().height(580.dp + shift).clipToBounds()) {
        val screen = maxWidth
        val side = (screen - 390.dp) / 2
        Box(Modifier.offset(y = shift).fillMaxWidth().height(580.dp)) {
            Canvas(Modifier.offset(x = side).size(390.dp, 580.dp)) {
                val dots = PathEffect.dashPathEffect(floatArrayOf(1f, 11f))
                scale(density, Offset.Zero) {
                    for (part in ROUTE) {
                        val path = PathParser().parsePathString(part).toPath()
                        drawPath(path, colors.textPrimary, style = Stroke(4f, cap = StrokeCap.Round, pathEffect = dots))
                    }
                }
            }
            Heading("Lakbay", Modifier.align(Alignment.TopCenter).offset(y = 44.dp), style = LakbayType.display)
            PlacedMedal("aguinaldo-shrine", 161.dp, (-46).dp, 196.dp, -8f)
            PlacedMedal("tagaytay-picnic-grove", 164.dp, screen - 122.dp, 206.dp, 9f)
            PlacedMedal("sky-ranch", 206.dp, (-62).dp, 378.dp, -6f)
            PlacedMedal("corregidor", 187.dp, screen - 142.dp, 384.dp, 7f)
            SvgArt(
                "mascot/mascot-${if (colors.isDark) "dark" else "light"}",
                98.dp,
                Modifier.offset(side + 146.dp, 362.dp),
                description = "A map pin in a salakot hat walking between landmark medals",
            )
            Bubble("Tara na!", Modifier.offset(side + 128.dp, 302.dp), large = true)
        }
    }
}
