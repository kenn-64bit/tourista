package ph.lakbay.core.reveal

import ph.lakbay.core.reveal.Ease.Companion.IN
import ph.lakbay.core.reveal.Ease.Companion.IN_OUT
import ph.lakbay.core.reveal.Ease.Companion.OUT
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private val SETTLE = Ease(0.16f, 0.9f, 0.3f, 1f)
private val DROP = Ease(0.7f, 0f, 0.9f, 0.4f)
private val GLIDE = Ease(0.45f, 0f, 0.4f, 1f)

private fun k(
    at: Float,
    value: Float,
    ease: Ease = Ease.LINEAR,
) = Key(at, value, ease)

/** The medal reveal of design section 7. Times are seconds, lengths are in the 390 by 844 frame. */
object RevealTimeline {
    /** From here the buttons work and the medal can be flipped. */
    const val READY = 6.87f

    /** The last confetti has fallen. */
    const val END = 9.7f

    const val BOX_OPENS = 2.1f
    const val STAR_SWAP = 3.64f
    const val PAN_GONE = 4.76f

    val panDown = Track(k(4.05f, 0f, GLIDE), k(4.75f, 1.25f))
    val camera =
        Track(
            k(0f, 1f, IN),
            k(1f, 1.05f, IN),
            k(1.85f, 1.3f, DROP),
            k(2.05f, 1.85f, SETTLE),
            k(2.4f, 1.7f),
            k(3.8f, 1.7f, GLIDE),
            k(4.5f, 1.6f),
        )

    val boxX =
        Track(
            k(1f, 0f),
            k(1.08f, -3f),
            k(1.16f, 3f),
            k(1.24f, 0f),
            k(1.5f, 0f),
            k(1.58f, -4f),
            k(1.66f, 4f),
            k(1.74f, -4f),
            k(1.82f, 4f),
            k(1.92f, 0f),
        )
    val boxY = Track(k(0.3f, 0f, SETTLE), k(0.42f, -20f, DROP), k(0.54f, 0f))
    val boxTurn =
        Track(
            k(0.3f, 0f, SETTLE),
            k(0.42f, -4f, DROP),
            k(0.54f, 0f),
            k(1f, 0f),
            k(1.08f, -2f),
            k(1.16f, 2f),
            k(1.24f, 0f),
            k(1.5f, 0f),
            k(1.58f, -3f),
            k(1.66f, 3f),
            k(1.74f, -3f),
            k(1.82f, 3f),
            k(1.92f, 0f),
        )
    val boxWide =
        Track(k(0.42f, 1f, DROP), k(0.54f, 1.04f, SETTLE), k(0.68f, 1f), k(1.82f, 1f), k(1.92f, 1.05f), k(2.1f, 1f))
    val boxTall =
        Track(k(0.42f, 1f, DROP), k(0.54f, 0.94f, SETTLE), k(0.68f, 1f), k(1.82f, 1f), k(1.92f, 0.93f), k(2.1f, 1f))

    val flapTurn = Track(k(2.1f, 70f, SETTLE), k(2.45f, 0f))
    val beam =
        Track(
            k(0.6f, 0f),
            k(0.62f, 0.03f),
            k(0.85f, 0.05f, SETTLE),
            k(1.05f, 1f),
            k(1.5f, 1.1f),
            k(2.05f, 1.5f),
            k(2.12f, 0f),
        )
    val raysWide =
        Track(
            k(2.1f, 0.1f, SETTLE),
            k(2.5f, 1f, IN_OUT),
            k(2.9f, 0.88f, IN_OUT),
            k(3.3f, 1f, GLIDE),
            k(3.8f, 0.6f),
        )
    val raysTall =
        Track(
            k(2.1f, 0.1f, SETTLE),
            k(2.5f, 1f, IN_OUT),
            k(2.9f, 0.82f, IN_OUT),
            k(3.3f, 1.05f, GLIDE),
            k(3.8f, 0.4f),
        )

    val itemY =
        Track(
            k(2.1f, 84f, SETTLE),
            k(2.75f, 0f),
            k(3.1f, 0f, GLIDE),
            k(3.6f, -34f, Ease(0.3f, 0f, 0.4f, 1f)),
            k(3.84f, -18f, Ease(0.6f, 0f, 0.85f, 0.5f)),
            k(4.24f, -340f),
        )
    val itemScale = Track(k(2.1f, 0.7f, SETTLE), k(2.75f, 1f))
    val itemAlpha = Track(k(4.24f, 1f), k(4.25f, 0f))

    val spinTurn = Track(k(3.16f, 0f, GLIDE), k(3.56f, 90f))
    val spinWide =
        Track(k(3.16f, 1f, GLIDE), k(3.56f, 0.72f, SETTLE), k(3.68f, 1f, IN_OUT), k(3.84f, 0.86f, IN), k(4.1f, 0.55f))
    val spinTall =
        Track(k(3.16f, 1f, GLIDE), k(3.56f, 0.72f, SETTLE), k(3.68f, 1f, IN_OUT), k(3.84f, 0.7f, IN), k(4.1f, 1.15f))

    /** 0 is the circle, 1 the dot, 2 the star. */
    val morph = Track(k(3.14f, 0f, Ease(0.5f, 0f, 0.7f, 0.6f)), k(3.36f, 1f, Ease(0.15f, 0.7f, 0.3f, 1f)), k(3.62f, 2f))
    val starFill = Track(k(3.1f, 0f, IN_OUT), k(3.26f, 1f))
    val ringAlpha = Track(k(3.52f, 0f), k(3.53f, 1f, SETTLE), k(3.95f, 0f))
    val ringScale = Track(k(3.53f, 0.4f, SETTLE), k(3.95f, 1.7f))
    val trailAlpha = Track(k(3.86f, 0f), k(3.92f, 0.9f), k(4.2f, 0.9f), k(4.25f, 0f))
    val trailLength = Track(k(3.86f, 0f), k(3.92f, 0.2f), k(4.2f, 1f))

    /** The shine across the box's medal, as a CSS background position in percent. */
    val smallShine = Track(k(2.65f, 100f, IN_OUT), k(3.15f, 0f))

    val flash = Track(k(2.07f, 0f), k(2.1f, 0.75f), k(2.28f, 0f))

    val emberAlpha = Track(k(2.1f, 0f), k(2.11f, 1f), k(2.7f, 1f), k(4.05f, 0.4f), k(9.4f, 0f))
    val emberY = Track(k(2.11f, 60f, SETTLE), k(2.7f, 0f), k(4.05f, -18f))
    val emberScale = Track(k(2.11f, 0.3f, SETTLE), k(2.7f, 1f))

    val leftSparkAlpha = Track(k(0.48f, 0f), k(0.49f, 1f), k(0.78f, 1f), k(0.79f, 0f))
    val leftSparkScale = Track(k(0.49f, 0.5f), k(0.6f, 1.15f), k(0.78f, 0.3f))
    val rightSparkAlpha = Track(k(1.5f, 0f), k(1.51f, 1f), k(1.85f, 1f), k(1.86f, 0f))
    val rightSparkScale = Track(k(1.51f, 0.5f), k(1.64f, 1.2f), k(1.85f, 0.3f))

    val firstGlintScale = glintScale(2.88f, 3.04f, 3.26f)
    val firstGlintTurn = glintTurn(2.88f, 3.04f, 3.26f)
    val secondGlintScale = glintScale(6.61f, 6.81f, 7.23f)
    val secondGlintTurn = glintTurn(6.61f, 6.81f, 7.23f)
    val thirdGlintScale = glintScale(6.75f, 6.91f, 7.2f)
    val thirdGlintTurn = glintTurn(6.75f, 6.91f, 7.2f)

    private fun glintScale(
        from: Float,
        top: Float,
        to: Float,
    ) = Track(k(from, 0f, SETTLE), k(top, 1f, IN), k(to, 0f))

    private fun glintTurn(
        from: Float,
        top: Float,
        to: Float,
    ) = Track(k(from, 0f, SETTLE), k(top, 12f, IN), k(to, 45f))

    val speedAlpha = Track(k(4.04f, 0f), k(4.05f, 0.85f, GLIDE), k(4.75f, 0.5f, OUT), k(5.35f, 0f))
    val speedY = Track(k(4.05f, -0.45f, GLIDE), k(4.75f, 0.12f, OUT), k(5.35f, 0.2f))

    private val FALL = Ease(0.25f, 0.35f, 0.2f, 1f)
    val medalShown = 4.4f
    val medalY = Track(k(4.4f, -440f, FALL), k(6f, 0f))
    val medalScale = Track(k(4.4f, 0.3f, FALL), k(6f, 1f))
    val medalTurn = Track(k(4.55f, 0f, Ease(0.4f, 0.05f, 0.35f, 1f)), k(6.55f, 360f))
    val bigShine = Track(k(6.4f, 100f, Ease(0.5f, 0f, 0.4f, 1f)), k(7f, 0f))
    val restingShine = Track(k(6.95f, 0f), k(7.4f, 1f))

    val burstScale = Track(k(5.45f, 0f, SETTLE), k(6.55f, 1f))
    val burstTurn = Track(k(5.45f, -12f, SETTLE), k(6.55f, 0f))
    val floorAlpha = Track(k(5.15f, 0f, SETTLE), k(6.05f, 1f))
    val floorWide = Track(k(5.15f, 0.2f, SETTLE), k(6.05f, 1f))
    val spikeAlpha = Track(k(6.61f, 0f), k(6.63f, 0.9f, SETTLE), k(7.15f, 0f))
    val spikeScale = Track(k(6.61f, 0.5f), k(6.63f, 0.62f, SETTLE), k(7.15f, 1.2f))

    /** How far the text block number [index] (name, markers, card, buttons) has come in, 0 to 1. */
    fun textIn(
        index: Int,
        time: Float,
    ): Float {
        val start = 6.2f + 0.12f * index
        return SETTLE.at((time - start) / 0.55f)
    }

    private const val MORPH_POINTS = 64
    private const val CIRCLE_RADIUS = 54f
    private const val DOT_RADIUS = 17f
    private const val STAR_RADIUS = 74f
    private const val STAR_PINCH = 3.3f

    /** The outline that turns the medal into a star, as x and y pairs in a 100 by 100 box. */
    fun outline(mix: Float): FloatArray {
        val points = FloatArray((MORPH_POINTS + 1) * 2)
        for (i in 0..MORPH_POINTS) {
            val angle = 2.0 * PI * i / MORPH_POINTS
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            points[i * 2] = 50f + between(mix, CIRCLE_RADIUS * c, DOT_RADIUS * c, STAR_RADIUS * star(c))
            points[i * 2 + 1] = 50f + between(mix, CIRCLE_RADIUS * s, DOT_RADIUS * s, STAR_RADIUS * star(s))
        }
        return points
    }

    private fun star(value: Float) = sign(value) * abs(value).pow(STAR_PINCH)

    private fun between(
        mix: Float,
        circle: Float,
        dot: Float,
        star: Float,
    ) = if (mix <= 1f) circle + (dot - circle) * mix else dot + (star - dot) * (mix - 1f)
}

/** One confetti piece's path: where it is [time] seconds into the reveal, measured from the burst point. */
class ConfettiPath(
    x: Float,
    swayX: Float,
    up: Float,
    fall: Float,
    rotation: Float,
    private val delay: Float,
) {
    private val across =
        Track(k(5.98f, 0f, Ease(0.1f, 0.7f, 0.4f, 1f)), k(7.2f, x, IN_OUT), k(8.1f, swayX, IN_OUT), k(8.9f, x))
    private val down =
        Track(k(5.98f, 0f, Ease(0.1f, 0.75f, 0.35f, 1f)), k(6.55f, up, Ease(0.45f, 0.05f, 0.75f, 0.6f)), k(8.9f, fall))
    private val turn = Track(k(5.98f, 0f), k(8.9f, rotation))

    fun visible(time: Float) = time - delay >= 5.98f && time - delay <= 8.9f

    fun x(time: Float) = across.at(time - delay)

    fun y(time: Float) = down.at(time - delay)

    fun rotation(time: Float) = turn.at(time - delay)

    fun size(time: Float) = grow.at(time - delay)

    fun flutter(time: Float) = flutterTrack.at(time - delay)

    private companion object {
        val grow = Track(k(5.98f, 0.2f, Ease(0.1f, 0.75f, 0.35f, 1f)), k(6.55f, 1f))
        val flutterTrack =
            Track(
                k(6.3f, 1f, IN_OUT),
                k(6.58f, -0.9f, IN_OUT),
                k(6.86f, 1f, IN_OUT),
                k(7.14f, -0.9f, IN_OUT),
                k(7.42f, 1f, IN_OUT),
                k(7.7f, -0.9f, IN_OUT),
                k(7.98f, 1f, IN_OUT),
                k(8.26f, -0.9f, IN_OUT),
                k(8.54f, 1f, IN_OUT),
                k(8.82f, -0.9f, IN_OUT),
                k(9.4f, 1f),
            )
    }
}
