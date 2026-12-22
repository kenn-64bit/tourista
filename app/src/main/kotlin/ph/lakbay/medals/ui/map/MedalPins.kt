package ph.lakbay.medals.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import ph.lakbay.core.MedalShape
import ph.lakbay.medals.R
import ph.lakbay.medals.ui.components.SvgDrawing
import ph.lakbay.medals.ui.theme.PinColors

private const val PIN_WIDTH_DP = 38f
private const val SELECTED_SCALE = 1.35f
private const val GROUP_RADIUS_DP = 21f
private const val GROUP_STROKE_DP = 2.5f
private const val RING_RADIUS_DP = 25f
private const val RING_STROKE_DP = 4f
private const val GROUP_TEXT_DP = 18f

/** The tip of a pin sits this far above the bottom of its drawing. */
const val PIN_TIP_GAP_DP = 2f

enum class PinState { OPEN, COLLECTED, SELECTED }

fun pinName(
    shape: MedalShape,
    state: PinState,
): String = "pin-${state.name.lowercase()}-${if (shape == MedalShape.HEXAGON) "hex" else "circle"}"

/** A pin from the design's drawings, at the screen's own density. */
fun pinBitmap(
    context: Context,
    name: String,
): Bitmap {
    val scale = if (name.startsWith("pin-selected")) SELECTED_SCALE else 1f
    val width = (PIN_WIDTH_DP * scale * context.resources.displayMetrics.density).toInt()
    return SvgDrawing.load(context, "map/$name").toBitmap(width)
}

private fun square(
    context: Context,
    radiusDp: Float,
    draw: (Canvas, Float, Float) -> Unit,
): Bitmap {
    val density = context.resources.displayMetrics.density
    val side = (radiusDp * 2 * density).toInt()
    val out = createBitmap(side, side)
    draw(Canvas(out), side / 2f, density)
    return out
}

/** The round marker that stands for [count] pins too close to show apart. */
fun groupBitmap(
    context: Context,
    count: Int,
): Bitmap =
    square(context, GROUP_RADIUS_DP + GROUP_STROKE_DP) { canvas, center, density ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = PinColors.groupRing.toArgb()
        canvas.drawCircle(center, center, (GROUP_RADIUS_DP + GROUP_STROKE_DP) * density, paint)
        paint.color = PinColors.group.toArgb()
        canvas.drawCircle(center, center, GROUP_RADIUS_DP * density, paint)
        paint.color = PinColors.groupText.toArgb()
        paint.typeface = ResourcesCompat.getFont(context, R.font.jost)
        paint.fontVariationSettings = "'wght' 600"
        paint.textSize = GROUP_TEXT_DP * density
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(count.toString(), center, center - (paint.ascent() + paint.descent()) / 2, paint)
    }

/** The ring around the group whose sheet is open. */
fun ringBitmap(context: Context): Bitmap =
    square(context, RING_RADIUS_DP + RING_STROKE_DP) { canvas, center, density ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = RING_STROKE_DP * density
        paint.color = PinColors.selectedRing.toArgb()
        canvas.drawCircle(center, center, RING_RADIUS_DP * density, paint)
    }
