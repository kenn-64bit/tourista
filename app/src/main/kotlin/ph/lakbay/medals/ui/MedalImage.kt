package ph.lakbay.medals.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.lakbay.core.LandmarkCatalogue
import java.io.IOException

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
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, landmarkId, back, maxPx) {
        value = withContext(Dispatchers.IO) { loadMedalBitmap(context, landmarkId, back, maxPx) }
    }
    val loaded = bitmap
    if (loaded == null) {
        Box(modifier)
        return
    }
    Image(
        bitmap = loaded,
        contentDescription = contentDescription,
        modifier = if (locked) modifier.alpha(LOCKED_ALPHA) else modifier,
        colorFilter = if (locked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
    )
}
