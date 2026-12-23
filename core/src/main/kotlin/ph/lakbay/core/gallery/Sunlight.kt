package ph.lakbay.core.gallery

/** A band of light across the medal. [at] is in half-widths from the centre when the phone is at rest. */
class Beam(
    val at: Float,
    val width: Float,
    val strength: Float,
    /** How far it slides for each unit of tilt. Bands that move at different speeds look like real reflections. */
    val speed: Float,
)

/**
 * How far the tilt has moved the light, each way from -1 to 1. The shine rests left of centre, so it has less room to
 * one side; both sides get the smaller room, and so answer alike.
 */
fun lightShift(shine: ShinePoint): Pair<Float, Float> {
    val room = 1f + ShinePoint.REST.x
    return ((shine.x - ShinePoint.REST.x) / room).coerceIn(-1f, 1f) to shine.y.coerceIn(-1f, 1f)
}

/** How the sunlight lies on a medal when the phone is at rest. */
object Sunlight {
    /** The angle the light falls at, in degrees from level. */
    const val SLANT = 20f

    /** One broad band just left of the middle, and a narrow one near the right edge. */
    val beams = listOf(Beam(-0.2f, 0.9f, 0.5f, 1f), Beam(0.78f, 0.35f, 0.3f, 1.3f))
}
