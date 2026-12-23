package ph.lakbay.medals.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.MedalShape
import ph.lakbay.medals.ui.components.hexagonPath
import ph.lakbay.medals.ui.theme.LakbayTheme
import java.io.IOException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SOURCE_PX = 1024
private const val LOCKED_ALPHA = 0.35f

/**
 * Loads a medal from the app's assets, scaled down so it is no larger than [maxPx].
 * Returns null for an unknown landmark, a missing file or an image that cannot be decoded.
 */
fun loadMedalBitmap(
    context: Context,
    landmarkId: String,
    back: Boolean,
    maxPx: Int,
): ImageBitmap? {
    val landmark = LandmarkCatalogue.byId(landmarkId) ?: return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(maxPx) }
    val path = if (back) landmark.backAsset else landmark.frontAsset
    return try {
        context.assets
            .open(path)
            .use { BitmapFactory.decodeStream(it, null, options) }
            ?.asImageBitmap()
    } catch (_: IOException) {
        // A missing or unreadable file draws nothing. The asset tests catch a missing file before release.
        null
    }
}

/** Power-of-two downscale so the 1024 px source is at least [maxPx] wide. Never below 1. */
internal fun sampleSizeFor(maxPx: Int): Int {
    var sample = 1
    val target = maxPx.coerceAtLeast(1)
    while (SOURCE_PX / (sample * 2) >= target) sample *= 2
    return sample
}

private const val RIM_STEPS = 24

/** The medal's own outline, [width] larger, drawn behind it: copies of its silhouette moved around a circle. */
private fun DrawScope.drawRim(
    medal: ImageBitmap,
    width: Float,
    color: Color,
) {
    val tint = ColorFilter.tint(color, BlendMode.SrcIn)
    val box = IntSize(size.width.roundToInt(), size.height.roundToInt())
    repeat(RIM_STEPS) { step ->
        val angle = 2 * PI * step / RIM_STEPS
        translate((cos(angle) * width).toFloat(), (sin(angle) * width).toFloat()) {
            drawImage(medal, dstSize = box, colorFilter = tint)
        }
    }
}

/**
 * A flat medal image. Locked medals are grey and faint (spec section 4).
 * Flipping is added with the medal case screen.
 */
@Composable
fun MedalImage(
    landmarkId: String,
    modifier: Modifier = Modifier,
    back: Boolean = false,
    locked: Boolean = false,
    contentDescription: String? = null,
    maxPx: Int = 512,
    rim: Dp = 0.dp,
) {
    val context = LocalContext.current
    var missing by remember(landmarkId, back, maxPx) { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(null, landmarkId, back, maxPx) {
        value = withContext(Dispatchers.IO) { loadMedalBitmap(context, landmarkId, back, maxPx) }
        missing = value == null
    }
    val loaded = bitmap
    if (loaded == null) {
        if (missing) MissingPicture(landmarkId, modifier, contentDescription) else Box(modifier)
        return
    }
    val rimColor = LakbayTheme.colors.accent
    val edged =
        if (rim <= 0.dp) {
            modifier
        } else {
            modifier.drawBehind { drawRim(loaded, rim.toPx(), rimColor) }
        }
    Image(
        bitmap = loaded,
        contentDescription = contentDescription,
        modifier = if (locked) edged.alpha(LOCKED_ALPHA) else edged,
        colorFilter = if (locked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
    )
}

/** Stands in for a medal whose file cannot be read (design section 5.8). No other picture is ever put there. */
@Composable
private fun MissingPicture(
    landmarkId: String,
    modifier: Modifier,
    description: String?,
) {
    val colors = LakbayTheme.colors
    val round = LandmarkCatalogue.byId(landmarkId)?.shape == MedalShape.ROUND
    val spoken = if (description == null) modifier else modifier.semantics { contentDescription = description }
    Canvas(spoken) {
        if (round) drawCircle(colors.skeleton) else drawPath(hexagonPath(size), colors.skeleton)
        val side = size.minDimension
        drawCircle(colors.background, side * 0.3f)
        // A frame with a hill in it: the usual sign for a picture.
        val frame = side * 0.28f
        val corner = Offset(center.x - frame / 2, center.y - frame / 2)
        val line = Stroke(2.dp.toPx(), join = StrokeJoin.Round)
        drawRect(colors.textSecondary, corner, Size(frame, frame), style = line)
        val hill =
            Path().apply {
                moveTo(corner.x, corner.y + frame * 0.8f)
                lineTo(corner.x + frame * 0.35f, corner.y + frame * 0.45f)
                lineTo(corner.x + frame * 0.55f, corner.y + frame * 0.65f)
                lineTo(corner.x + frame * 0.72f, corner.y + frame * 0.5f)
                lineTo(corner.x + frame, corner.y + frame * 0.78f)
            }
        drawPath(hill, colors.textSecondary, style = line)
    }
}
