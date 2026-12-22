package ph.lakbay.core.scan

import kotlin.math.max
import kotlin.math.min

/** A point in the coordinates of the on-screen camera view, in pixels. */
data class ViewPoint(
    val x: Float,
    val y: Float,
)

/** The clear square in the middle of the scanner, in view pixels. */
data class ScanSquare(
    val left: Float,
    val top: Float,
    val size: Float,
) {
    val right: Float get() = left + size
    val bottom: Float get() = top + size

    fun contains(point: ViewPoint): Boolean = point.x in left..right && point.y in top..bottom

    companion object {
        /** Share of the shorter side of the view that the square takes. */
        const val SIDE_SHARE = 0.62f

        fun centred(
            viewWidth: Float,
            viewHeight: Float,
        ): ScanSquare {
            val size = min(viewWidth, viewHeight) * SIDE_SHARE
            return ScanSquare((viewWidth - size) / 2f, (viewHeight - size) / 2f, size)
        }
    }
}

/** Works out where a code seen in a camera frame lands on screen, so only codes inside the square count. */
object ScanGeometry {
    /**
     * The camera view fills its box and crops the overflow (centre crop). [frameWidth] and [frameHeight] are the
     * frame as it is shown, that is after rotation. Returns where the point (x, y) of that frame appears in the view.
     */
    fun frameToView(
        x: Float,
        y: Float,
        frameWidth: Float,
        frameHeight: Float,
        viewWidth: Float,
        viewHeight: Float,
    ): ViewPoint {
        require(frameWidth > 0f && frameHeight > 0f && viewWidth > 0f && viewHeight > 0f) { "sizes must be positive" }
        val scale = max(viewWidth / frameWidth, viewHeight / frameHeight)
        val offsetX = (viewWidth - frameWidth * scale) / 2f
        val offsetY = (viewHeight - frameHeight * scale) / 2f
        return ViewPoint(x * scale + offsetX, y * scale + offsetY)
    }

    /** Frame size as shown: a frame turned by 90 or 270 degrees swaps its sides. */
    fun shownSize(
        width: Int,
        height: Int,
        rotationDegrees: Int,
    ): Pair<Int, Int> = if (rotationDegrees % 180 == 0) width to height else height to width

    /**
     * Moves a point of the raw camera buffer ([width] x [height]) to the upright picture. [rotationDegrees] is how far
     * the buffer must be turned clockwise to be upright (0, 90, 180 or 270).
     */
    fun upright(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Int,
    ): ViewPoint =
        when (((rotationDegrees % 360) + 360) % 360) {
            90 -> ViewPoint(height - y, x)
            180 -> ViewPoint(width - x, height - y)
            270 -> ViewPoint(y, width - x)
            else -> ViewPoint(x, y)
        }
}
