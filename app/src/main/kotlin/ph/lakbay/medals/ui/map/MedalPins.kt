package ph.lakbay.medals.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap

private const val PIN_WIDTH_PX = 84
private const val PIN_HEIGHT_PX = 112
private const val OUTLINE_PX = 4f
private const val OUTLINE_COLOR = 0xFF2B2F33.toInt()
private const val DOT_COLOR = 0xFFFFFFFF.toInt()

/** Grey for a landmark that has not been visited. */
const val PIN_GREY_RGB = 0x9AA0A6

/** A plain map pin: a round head and a point at the bottom, with a white dot. [colorRgb] is 0xRRGGBB. */
fun mapPin(colorRgb: Int): Bitmap {
    val out = createBitmap(PIN_WIDTH_PX, PIN_HEIGHT_PX)
    val canvas = Canvas(out)
    val radius = PIN_WIDTH_PX / 2f - OUTLINE_PX
    val cx = PIN_WIDTH_PX / 2f
    val cy = radius + OUTLINE_PX
    val tipY = PIN_HEIGHT_PX - OUTLINE_PX

    val shape =
        Path().apply {
            addCircle(cx, cy, radius, Path.Direction.CW)
            // A triangle from the sides of the head down to the tip makes the teardrop.
            moveTo(cx - radius * 0.8f, cy + radius * 0.6f)
            lineTo(cx, tipY)
            lineTo(cx + radius * 0.8f, cy + radius * 0.6f)
            close()
        }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() or colorRgb }
    val outline =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = OUTLINE_PX
            strokeJoin = Paint.Join.ROUND
            color = OUTLINE_COLOR
        }
    canvas.drawPath(shape, fill)
    canvas.drawPath(shape, outline)
    canvas.drawCircle(cx, cy, radius * 0.38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DOT_COLOR })
    return out
}
