package ph.lakbay.medals.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ph.lakbay.core.MedalShape
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.Motion

/** The hexagon of design section 5.8, drawn in a 100 by 111 box. */
private const val HEXAGON =
    "M56 2.500 L93 24 Q99 27.500 99 34 L99 77 Q99 83.500 93 87 L56 108.500 Q50 111.500 44 108.500 L7 87 " +
        "Q1 83.500 1 77 L1 34 Q1 27.500 7 24 L44 2.500 Q50 -.5 56 2.500 Z"

object HexagonShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = PathParser().parsePathString(HEXAGON).toPath()
        val matrix =
            androidx.compose.ui.graphics
                .Matrix()
        matrix.scale(size.width / 100f, size.height / 111f)
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

fun hexagonPath(size: Size): Path =
    PathParser().parsePathString(HEXAGON).toPath().also {
        val matrix =
            androidx.compose.ui.graphics
                .Matrix()
        matrix.scale(size.width / 100f, size.height / 111f)
        it.transform(matrix)
    }

/** The ten progress markers, read as one item (design section 5.4). [shapes] lists collected ones first. */
@Composable
fun ProgressMarkers(
    shapes: List<MedalShape>,
    earned: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    val outline = if (colors.isDark) colors.accent else colors.textLink
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(342f / 32f)
            .semantics { contentDescription = "$earned of ${shapes.size} medals collected" },
    ) {
        val unit = size.width / 342f
        val line = Stroke(2 * unit)
        shapes.forEachIndexed { i, shape ->
            val center = Offset((16 + 34 * i) * unit, 16 * unit)
            val collected = i < earned
            val color = if (collected) outline else colors.borderMarker
            if (shape == MedalShape.ROUND) {
                if (collected) drawCircle(colors.accent, 12 * unit, center)
                drawCircle(color, 12 * unit, center, style = line)
            } else {
                val path = hexagonPath(Size(22 * unit, 26 * unit))
                path.translate(Offset(center.x - 11 * unit, center.y - 13 * unit))
                if (collected) drawPath(path, colors.accent)
                drawPath(path, color, style = line)
            }
        }
    }
}

/** A ring at 30% with a quarter arc that turns (design section 5.12). */
@Composable
fun Spinner(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val turn =
        if (reducedMotion()) {
            0f
        } else {
            val spin = rememberInfiniteTransition(label = "spinner")
            val angle by spin.animateFloat(
                0f,
                360f,
                infiniteRepeatable(tween(Motion.SPINNER_MS, easing = androidx.compose.animation.core.LinearEasing)),
                label = "angle",
            )
            angle
        }
    Canvas(modifier) {
        val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val inset = Offset(stroke.width / 2, stroke.width / 2)
        val inner = Size(size.width - stroke.width, size.height - stroke.width)
        drawArc(color.copy(alpha = 0.3f), 0f, 360f, false, inset, inner, style = stroke)
        drawArc(color, turn - 90f, 90f, false, inset, inner, style = stroke)
    }
}

/** A pulsing loading shape the size of the content it stands for. */
@Composable
fun Skeleton(
    modifier: Modifier,
    shape: Shape =
        androidx.compose.foundation.shape
            .RoundedCornerShape(6.dp),
) {
    val alpha =
        if (reducedMotion()) {
            1f
        } else {
            val pulse = rememberInfiniteTransition(label = "skeleton")
            val value by pulse.animateFloat(
                1f,
                0.45f,
                infiniteRepeatable(tween(Motion.PULSE_MS / 2, easing = Motion.pulse), RepeatMode.Reverse),
                label = "pulse",
            )
            value
        }
    Box(modifier.graphicsLayer { this.alpha = alpha }.background(LakbayTheme.colors.skeleton, shape))
}
