package ph.lakbay.medals.ui.medals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.components.reducedMotion
import ph.lakbay.medals.ui.components.rememberTiltShine
import ph.lakbay.medals.ui.components.sunshine
import ph.lakbay.medals.ui.components.tiltGloss
import ph.lakbay.medals.ui.theme.Motion

private const val FRONT_SUN = 1f
private const val BACK_SUN = 0.5f

/** Clear space around the image, so the layer that carries the gloss does not cut the rim off. */
private const val RIM_ROOM_DP = 5

/** What the reveal adds to the medal while it plays. Each is read while drawing, so a frame costs no layout. */
class MedalMotion(
    /** An extra turn about the vertical axis, in degrees. */
    val spin: () -> Float = { 0f },
    /** The one-off gleam as a CSS background position, or null when there is none. */
    val gleam: () -> Float? = { null },
    /** How strongly the tilt shine shows, 0 to 1. */
    val shine: () -> Float = { 1f },
)

/**
 * A collected medal that leans and shines as the phone tilts, and turns over when tapped. Both sides are flat images
 * turned about the vertical axis, so there is no 3D model.
 */
@Composable
fun FlippableMedal(
    landmarkId: String,
    name: String,
    modifier: Modifier = Modifier,
    rim: Dp = 4.dp,
    motion: MedalMotion = remember { MedalMotion() },
    enabled: Boolean = true,
) {
    var flipped by rememberSaveable(landmarkId) { mutableStateOf(false) }
    val still = reducedMotion()
    val turn by animateFloatAsState(
        if (flipped) 180f else 0f,
        if (still) snap() else tween(Motion.FLIP_MS, easing = Motion.flip),
        label = "flip",
    )
    val (shineState, drag) = rememberTiltShine()
    val distance = 11f * LocalDensity.current.density
    // Which side faces the person.
    val back by remember(motion) { derivedStateOf { (turn + motion.spin()).mod(360f) in 90f..270f } }
    val label =
        if (flipped) "$name medal, back. Flip to the front" else "$name medal, front. Flip to see the back"

    Box(
        modifier
            .then(drag)
            .graphicsLayer {
                // Read while drawing, so following the phone costs no recomposition.
                val shine = shineState.value
                rotationY = turn + motion.spin() + if (still) 0f else shine.leanAcross * motion.shine()
                rotationX = if (still) 0f else shine.leanUp * motion.shine()
                cameraDistance = distance
            }.semantics { contentDescription = label }
            .clickable(enabled = enabled, role = Role.Button) { flipped = !flipped },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Past halfway the image is seen from behind, so it is turned again to read the right way round.
                    rotationY = if (back) 180f else 0f
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    val strength = motion.shine()
                    sunshine(shineState.value, strength * if (back) BACK_SUN else FRONT_SUN)
                    if (!back) motion.gleam()?.let { tiltGloss(it, 1f) }
                },
        ) {
            MedalImage(
                landmarkId,
                Modifier.fillMaxSize().padding(RIM_ROOM_DP.dp),
                back = back,
                maxPx = 1024,
                rim = rim,
            )
        }
    }
}
