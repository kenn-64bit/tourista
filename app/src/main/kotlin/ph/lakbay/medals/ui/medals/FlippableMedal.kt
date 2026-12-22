package ph.lakbay.medals.ui.medals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ph.lakbay.medals.ui.MedalImage

/** Half a second, as the spec asks (section 4). */
const val FLIP_MILLIS = 500

/**
 * A collected medal that flips to its other side when tapped. Both sides are flat images turned about the vertical
 * axis, so there is no 3D model. Locked medals do not flip: they are drawn by [MedalImage] and nothing else.
 */
@Composable
fun FlippableMedal(
    landmarkId: String,
    name: String,
    modifier: Modifier = Modifier,
) {
    var flipped by rememberSaveable(landmarkId) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (flipped) 180f else 0f, tween(FLIP_MILLIS), label = "flip")
    val distance = 12f * LocalDensity.current.density
    val side = if (flipped) "back" else "front"
    Box(
        modifier
            .graphicsLayer {
                rotationY = turn
                cameraDistance = distance
            }.semantics { contentDescription = "$name medal, $side. Tap to turn it over." }
            .clickable(role = Role.Button) { flipped = !flipped },
    ) {
        if (turn <= 90f) {
            MedalImage(landmarkId, Modifier.matchParentSize(), back = false, maxPx = 1024)
        } else {
            // Past halfway the image is seen from behind, so it is turned again to read the right way round.
            Box(Modifier.matchParentSize().graphicsLayer { rotationY = 180f }) {
                MedalImage(landmarkId, Modifier.matchParentSize(), back = true, maxPx = 1024)
            }
        }
    }
}
