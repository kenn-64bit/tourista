package ph.lakbay.medals.ui.components

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.theme.ButtonPaint
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Motion
import ph.lakbay.medals.ui.theme.Space

/** The keyboard focus ring of design section 6.8: 3 of ink, a 2 gap, then pink. */
@Composable
fun Modifier.focusRing(corner: Dp = Corners.control): Modifier {
    var focused by remember { mutableStateOf(false) }
    val colors = LakbayTheme.colors
    val watched = onFocusChanged { focused = it.isFocused }
    return if (focused) {
        watched
            .border(3.dp, colors.textPrimary, RoundedCornerShape(corner))
            .border(5.dp, colors.background, RoundedCornerShape(corner))
            .border(6.dp, colors.accent, RoundedCornerShape(corner))
    } else {
        watched
    }
}

private const val PRESSED_SHADE = 0.08f

/** Draws the raised look of design section 5.1 behind the content. [shade] darkens it while pressed. */
@Composable
fun Modifier.raised(
    paint: ButtonPaint,
    shade: Float = 0f,
    corner: Dp = Corners.control,
): Modifier {
    fun Color.darken() = lerp(this, Color.Black.copy(alpha = alpha), shade)
    return drawBehind {
        val radius = CornerRadius(corner.toPx())
        paint.shadow?.let { shadow ->
            val native =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = paint.bottom.toArgb()
                    setShadowLayer(paint.shadowBlur.dp.toPx(), 0f, 2.dp.toPx(), shadow.toArgb())
                }
            drawIntoCanvas {
                it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, radius.x, radius.y, native)
            }
        }
        val gradient =
            Brush.verticalGradient(
                0f to paint.top.darken(),
                0.42f to paint.middle.darken(),
                1f to paint.bottom.darken(),
            )
        drawRoundRect(gradient, cornerRadius = radius)
        paint.border?.let {
            val half = 0.5.dp.toPx()
            drawRoundRect(
                it.darken(),
                Offset(half, half),
                Size(size.width - half * 2, size.height - half * 2),
                radius,
                style = Stroke(half * 2),
            )
        }

        // A line along one inside edge: the shape minus the same shape moved away from that edge.
        fun edge(
            color: Color,
            move: Float,
        ) {
            val whole = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, radius)) }
            val moved = Path().apply { addRoundRect(RoundRect(0f, move, size.width, size.height + move, radius)) }
            drawPath(Path.combine(PathOperation.Difference, whole, moved), color.darken())
        }
        paint.lightLine?.let { edge(it, 1.dp.toPx()) }
        paint.darkLine?.let { edge(it, -1.dp.toPx()) }
    }
}

enum class ButtonKind { MAIN, SECOND, NEUTRAL, DELETE }

/** A raised surface that can be pressed: 8% darker and 1 lower. Every button is built from this. */
@Composable
fun RaisedSurface(
    paint: ButtonPaint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val still = reducedMotion()
    val press by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (still) snap() else tween(Motion.PRESS_MS, easing = Motion.press),
        label = "press",
    )
    Row(
        modifier
            .graphicsLayer { translationY = if (still) 0f else press * 1.dp.toPx() }
            .focusRing()
            .raised(paint, press * PRESSED_SHADE)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * The one button of the app. A button that is not ready is flat. While [loading] it keeps its look and shows a
 * spinner before the label.
 */
@Composable
fun LakbayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.MAIN,
    ready: Boolean = true,
    loading: Boolean = false,
    icon: String? = null,
    minHeight: Dp = 52.dp,
) {
    val colors = LakbayTheme.colors
    val look =
        when (kind) {
            ButtonKind.MAIN -> colors.buttonMain
            ButtonKind.SECOND -> colors.buttonSecond
            ButtonKind.NEUTRAL -> colors.buttonNeutral
            ButtonKind.DELETE -> colors.buttonDelete
        }
    val paint = if (ready || loading) look else colors.buttonNotReady
    RaisedSurface(paint, onClick, modifier.defaultMinSize(minHeight = minHeight), enabled = ready && !loading) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = Space.m),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                Spinner(paint.text, Modifier.size(22.dp))
            } else if (icon != null) {
                Icon(icon, paint.text, size = 22.dp)
            }
            Text(text, color = paint.text, style = LakbayType.label, textAlign = TextAlign.Center)
        }
    }
}

/** A button with no background: a link, or the Delete account line. */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LakbayTheme.colors.textLink,
    style: TextStyle = LakbayType.label,
) {
    Box(
        modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .focusRing()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, style = style, textAlign = TextAlign.Center)
    }
}

/** A 48 by 48 button that is only an icon. [label] is what a screen reader says. */
@Composable
fun IconAction(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LakbayTheme.colors.textPrimary,
) {
    Box(
        modifier
            .size(48.dp)
            .focusRing()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, color)
    }
}
