package ph.lakbay.medals.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ph.lakbay.medals.ui.MedalImage

/** Satin bone white, the colour of every medal edge (spec section 4). */
val BoneWhite = Color(0xFFF8F3E8)

private val Scrim = Color(0xAA000000)

/**
 * Everything outside the square is greyed out. [roundness] runs 0 (square) to 1 (circle): while the server checks,
 * the square curls into a round blank medal. [spin] is the turn of that medal in radians.
 */
@Composable
fun ScanWindow(
    left: Float,
    top: Float,
    size: Float,
    roundness: Float,
    spin: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxSize()) {
        val radius = CornerRadius(size * 0.5f * roundness + 8f * (1f - roundness))
        val hole = RoundRect(left, top, left + size, top + size, radius)
        val path =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(
                    androidx.compose.ui.geometry
                        .Rect(Offset.Zero, this@Canvas.size),
                )
                addRoundRect(hole)
            }
        drawPath(path, Scrim)
        drawRoundRect(
            BoneWhite,
            Offset(left, top),
            Size(size, size),
            radius,
            style = Stroke(width = 3f),
        )
        if (roundness > 0f) {
            // A blank medal: bone-white face with a ring, turning about its vertical axis like a flat coin.
            val widthScale = kotlin.math.abs(kotlin.math.cos(spin))
            val w = size * widthScale
            drawRoundRect(
                BoneWhite,
                Offset(left + (size - w) / 2f, top),
                Size(w, size),
                CornerRadius(w / 2f * roundness, size / 2f * roundness),
                alpha = roundness,
            )
        }
    }
}

/** The landmark's medal flipping in after an award: a flat image turned from edge-on to face-on. */
@Composable
fun AwardedMedal(
    landmarkId: String,
    turn: Float,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(260.dp).graphicsLayer {
                rotationY = turn
                cameraDistance = 12f * density
            },
        ) {
            MedalImage(landmarkId, Modifier.fillMaxSize(), maxPx = 1024)
        }
    }
}
