package ph.lakbay.medals.ui.reveal

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import org.json.JSONArray
import ph.lakbay.core.reveal.ConfettiPath
import ph.lakbay.core.reveal.RaySway
import ph.lakbay.core.reveal.RevealTimeline
import ph.lakbay.medals.ui.components.SvgDrawing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The frame every reveal drawing is made in. */
const val FRAME_WIDTH = 390f
const val FRAME_HEIGHT = 844f

private const val ITEM_SIZE = 84f
private const val ITEM_LEFT = 153f
private const val ITEM_TOP = 392f
private const val ITEM_RIM = 2f
private const val RIM_COPIES = 16

private const val RAY_X = 195f
private const val RAY_Y = 246f

/** One spike of the ring behind the medal: its tip and the two corners of its base. */
private class Ray(
    val points: FloatArray,
    val color: Int,
)

/** The scenery behind the medal, except the spikes, fades over this long once the medal has landed. */
private const val SCENERY_FADE_SECONDS = 0.4f

private class Piece(
    val shape: String,
    val width: Float,
    val height: Float,
    val color: Int,
    val path: ConfettiPath,
)

/** The colors of the reveal that come from the theme. */
class RevealPaints(
    val background: Int,
    val star: Int,
    val rim: Int,
    val flash: Int,
)

/**
 * Draws the layers of the medal reveal. Everything is drawn in frame units; the caller scales the canvas so the frame
 * covers the screen.
 */
class RevealScene(
    private val context: Context,
    private val dark: Boolean,
    private val colors: RevealPaints,
    private val medal: android.graphics.Bitmap?,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pieces = readConfetti()
    private val rays = readRays()
    private val spikePath = Path()
    private val hexagon =
        Path().apply {
            // Six corners of a hexagon in a box of 1 by 1, point up.
            for (i in 0 until 6) {
                val angle = PI / 3 * i - PI / 2
                val x = 0.5f + 0.5f * cos(angle).toFloat()
                val y = 0.5f + 0.5f * sin(angle).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

    private fun art(name: String) = SvgDrawing.load(context, "reveal/${if (dark) "dark" else "light"}/$name")

    /** A full-frame drawing, moved, scaled and turned about ([pivotX], [pivotY]). */
    private fun Canvas.layer(
        name: String,
        alpha: Float = 1f,
        dx: Float = 0f,
        dy: Float = 0f,
        wide: Float = 1f,
        tall: Float = 1f,
        turn: Float = 0f,
        pivotX: Float = 0f,
        pivotY: Float = 0f,
    ) {
        if (alpha <= 0f || wide == 0f || tall == 0f) return
        faded(alpha) {
            withTranslation(dx, dy) {
                translate(pivotX, pivotY)
                rotate(turn)
                scale(wide, tall)
                translate(-pivotX, -pivotY)
                art(name).draw(this, FRAME_WIDTH)
            }
        }
    }

    private fun Canvas.faded(
        alpha: Float,
        draw: Canvas.() -> Unit,
    ) {
        if (alpha >= 1f) {
            draw()
            return
        }
        val saved = saveLayerAlpha(null, (alpha * 255).toInt().coerceIn(0, 255))
        draw()
        restoreToCount(saved)
    }

    private fun Canvas.glint(
        x: Float,
        y: Float,
        scale: Float,
        turn: Float,
    ) {
        if (scale <= 0f) return
        val star = art("glint-star")
        val side = star.viewBox.width() * scale
        withTranslation(x, y) {
            rotate(turn)
            translate(-side / 2, -side / 2)
            star.draw(this, side)
        }
    }

    /** Everything behind the big medal. The spikes stay, and [seconds] keeps them moving. */
    fun stage(
        canvas: Canvas,
        t: Float,
        seconds: Float,
    ) = with(canvas) {
        drawColor(colors.background)
        // Once everything has landed, the rest of the scenery leaves.
        val scenery = (1f - (t - RevealTimeline.READY) / SCENERY_FADE_SECONDS).coerceIn(0f, 1f)
        if (scenery > 0f) faded(scenery) { art("stage-1-panels").draw(this, FRAME_WIDTH) }
        spikes(this, t, seconds)
        if (scenery == 0f) return@with
        faded(scenery) {
            layer(
                "stage-3-floor-shadow",
                alpha = RevealTimeline.floorAlpha.at(t),
                wide = RevealTimeline.floorWide.at(t),
                pivotX = 195f,
                pivotY = 408f,
            )
            layer(
                "stage-4-speed-lines",
                alpha = RevealTimeline.speedAlpha.at(t),
                dy = RevealTimeline.speedY.at(t) * FRAME_HEIGHT,
            )
            val spike = RevealTimeline.spikeScale.at(t)
            layer(
                "stage-5-focus-spikes",
                alpha = RevealTimeline.spikeAlpha.at(t),
                wide = spike,
                tall = spike,
                pivotX = 195f,
                pivotY = 240f,
            )
        }
    }

    private fun spikes(
        canvas: Canvas,
        t: Float,
        seconds: Float,
    ) {
        val burst = RevealTimeline.burstScale.at(t)
        if (burst <= 0f) return
        paint.reset()
        paint.isAntiAlias = true
        canvas.withTranslation(RAY_X, RAY_Y) {
            rotate(RevealTimeline.burstTurn.at(t) + RaySway.turn(seconds))
            scale(burst, burst)
            rays.forEachIndexed { index, ray ->
                val reach = RaySway.reach(index, seconds)
                val (tipX, tipY) = ray.points[2] to ray.points[3]
                spikePath.rewind()
                spikePath.moveTo(ray.points[0] - RAY_X, ray.points[1] - RAY_Y)
                spikePath.lineTo((tipX - RAY_X) * reach, (tipY - RAY_Y) * reach)
                spikePath.lineTo(ray.points[4] - RAY_X, ray.points[5] - RAY_Y)
                spikePath.close()
                paint.color = ray.color
                drawPath(spikePath, paint)
            }
        }
    }

    /** The spikes are read from their drawing, so each can be stretched on its own. */
    private fun readRays(): List<Ray> {
        val svg =
            context.assets
                .open("art/reveal/${if (dark) "dark" else "light"}/stage-2-rays.svg")
                .bufferedReader()
                .use { it.readText() }
        return Regex("""<polygon points="([^"]+)" fill="(#[0-9A-Fa-f]{6})"""")
            .findAll(svg)
            .map { found ->
                val (points, color) = found.destructured
                Ray(points.split(' ', ',').map { it.toFloat() }.toFloatArray(), color.toColorInt())
            }.toList()
    }

    /** The glints and confetti, above the medal and behind the text. */
    fun sparkle(
        canvas: Canvas,
        t: Float,
        confetti: Boolean,
    ) = with(canvas) {
        glint(286f, 166f, RevealTimeline.secondGlintScale.at(t) * 1.15f, RevealTimeline.secondGlintTurn.at(t))
        glint(112f, 330f, RevealTimeline.thirdGlintScale.at(t) * 0.5f, RevealTimeline.thirdGlintTurn.at(t))
        if (!confetti) return@with
        paint.reset()
        paint.isAntiAlias = true
        for (piece in pieces) {
            if (!piece.path.visible(t)) continue
            val size = piece.path.size(t)
            paint.color = piece.color
            withTranslation(195f + piece.path.x(t), 246f + piece.path.y(t)) {
                rotate(piece.path.rotation(t))
                scale(piece.width * size, piece.height * size * piece.path.flutter(t))
                translate(-0.5f, -0.5f)
                when (piece.shape) {
                    "ellipse" -> drawOval(0f, 0f, 1f, 1f, paint)
                    "hexagon" -> drawPath(hexagon, paint)
                    else -> drawRect(0f, 0f, 1f, 1f, paint)
                }
            }
        }
    }

    /** The box scene, which covers everything until the view moves up, and then the flash. */
    fun box(
        canvas: Canvas,
        t: Float,
    ) {
        with(canvas) {
            if (t < RevealTimeline.PAN_GONE) {
                withTranslation(0f, RevealTimeline.panDown.at(t) * FRAME_HEIGHT) { boxScene(this, t) }
            }
            val flash = RevealTimeline.flash.at(t)
            if (flash > 0f) {
                paint.reset()
                paint.color = colors.flash
                paint.alpha = (flash * 255).toInt()
                drawPaint(paint)
            }
        }
    }

    private fun boxScene(
        canvas: Canvas,
        t: Float,
    ) = with(canvas) {
        paint.reset()
        paint.shader =
            LinearGradient(
                0f,
                -160f,
                0f,
                0f,
                colors.background and 0x00FFFFFF,
                colors.background,
                Shader.TileMode.CLAMP,
            )
        drawRect(-FRAME_WIDTH, -160f, FRAME_WIDTH * 2, 0f, paint)
        paint.shader = null
        paint.color = colors.background
        drawRect(-FRAME_WIDTH, 0f, FRAME_WIDTH * 2, FRAME_HEIGHT, paint)

        val camera = RevealTimeline.camera.at(t)
        withSave {
            scale(camera, camera, 195f, 505f)
            art("box-1-pile-back").draw(this, FRAME_WIDTH)
            layer("box-2-light-beam", wide = RevealTimeline.beam.at(t), pivotX = 195f)
            art("box-3-pile-middle").draw(this, FRAME_WIDTH)
            val open = t >= RevealTimeline.BOX_OPENS
            if (open) {
                art("box-4-open-inside").draw(this, FRAME_WIDTH)
                val flap = RevealTimeline.flapTurn.at(t)
                layer("box-5-flap-left", turn = flap, pivotX = 140f, pivotY = 470f)
                layer("box-6-flap-right", turn = -flap, pivotX = 250f, pivotY = 470f)
                layer(
                    "box-7-rays",
                    wide = RevealTimeline.raysWide.at(t),
                    tall = RevealTimeline.raysTall.at(t),
                    pivotX = 195f,
                    pivotY = 480f,
                )
            }
            item(this, t)
            layer(
                if (open) "box-8-front-open" else "box-9-closed",
                dx = RevealTimeline.boxX.at(t),
                dy = RevealTimeline.boxY.at(t),
                wide = RevealTimeline.boxWide.at(t),
                tall = RevealTimeline.boxTall.at(t),
                turn = RevealTimeline.boxTurn.at(t),
                pivotX = 195f,
                pivotY = 548f,
            )
            art("box-10-pile-front").draw(this, FRAME_WIDTH)
            val left = RevealTimeline.leftSparkScale.at(t)
            layer(
                "box-11-spark-left",
                alpha = RevealTimeline.leftSparkAlpha.at(t),
                wide = left,
                tall = left,
                pivotX = 132f,
                pivotY = 440f,
            )
            val right = RevealTimeline.rightSparkScale.at(t)
            layer(
                "box-12-spark-right",
                alpha = RevealTimeline.rightSparkAlpha.at(t),
                wide = right,
                tall = right,
                pivotX = 262f,
                pivotY = 436f,
            )
            val ember = RevealTimeline.emberScale.at(t)
            layer(
                "box-13-embers",
                alpha = RevealTimeline.emberAlpha.at(t),
                dy = RevealTimeline.emberY.at(t),
                wide = ember,
                tall = ember,
            )
            glint(224f, 403f, RevealTimeline.firstGlintScale.at(t) * 0.6f, RevealTimeline.firstGlintTurn.at(t))
        }
    }

    /** The medal that comes out of the box, becomes a star and flies away. */
    private fun item(
        canvas: Canvas,
        t: Float,
    ) = with(canvas) {
        val alpha = RevealTimeline.itemAlpha.at(t)
        if (alpha <= 0f) return@with
        val half = ITEM_SIZE / 2
        withTranslation(ITEM_LEFT + half, ITEM_TOP + half + RevealTimeline.itemY.at(t)) {
            val scale = RevealTimeline.itemScale.at(t)
            scale(scale, scale)
            trail(this, t)
            ring(this, t)
            rotate(RevealTimeline.spinTurn.at(t))
            scale(RevealTimeline.spinWide.at(t), RevealTimeline.spinTall.at(t))
            translate(-half, -half)
            if (t >= RevealTimeline.STAR_SWAP) {
                art("star").draw(this, ITEM_SIZE)
            } else {
                morphingMedal(this, t)
            }
        }
    }

    private fun trail(
        canvas: Canvas,
        t: Float,
    ) {
        val alpha = RevealTimeline.trailAlpha.at(t)
        val length = RevealTimeline.trailLength.at(t) * 190f
        if (alpha <= 0f || length <= 0f) return
        paint.reset()
        val top = 4f
        paint.shader =
            LinearGradient(0f, top, 0f, top + length, colors.star, colors.star and 0x00FFFFFF, Shader.TileMode.CLAMP)
        paint.alpha = (alpha * 255).toInt()
        canvas.drawRect(-6f, top, 6f, top + length, paint)
    }

    private fun ring(
        canvas: Canvas,
        t: Float,
    ) {
        val alpha = RevealTimeline.ringAlpha.at(t)
        if (alpha <= 0f) return
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = colors.star
        paint.alpha = (alpha * 255).toInt()
        canvas.drawCircle(0f, 0f, (ITEM_SIZE / 2 + 6f) * RevealTimeline.ringScale.at(t), paint)
    }

    private fun morphingMedal(
        canvas: Canvas,
        t: Float,
    ) = with(canvas) {
        val points = RevealTimeline.outline(RevealTimeline.morph.at(t))
        val unit = ITEM_SIZE / 100f
        val clip = Path()
        clip.moveTo(points[0] * unit, points[1] * unit)
        for (i in 2 until points.size step 2) clip.lineTo(points[i] * unit, points[i + 1] * unit)
        clip.close()
        val bounds = RectF(-12f, -12f, ITEM_SIZE + 12f, ITEM_SIZE + 12f)
        withSave {
            clipPath(clip)
            val image = medal ?: return@withSave
            val box = RectF(0f, 0f, ITEM_SIZE, ITEM_SIZE)
            paint.reset()
            paint.isAntiAlias = true
            paint.isFilterBitmap = true
            paint.colorFilter = PorterDuffColorFilter(colors.rim, PorterDuff.Mode.SRC_IN)
            for (i in 0 until RIM_COPIES) {
                val angle = 2 * PI * i / RIM_COPIES
                withTranslation((cos(angle) * ITEM_RIM).toFloat(), (sin(angle) * ITEM_RIM).toFloat()) {
                    drawBitmap(image, null, box, paint)
                }
            }
            paint.colorFilter = null
            val saved = saveLayer(bounds, null)
            drawBitmap(image, null, box, paint)
            gleam(this, RevealTimeline.smallShine.at(t), ITEM_SIZE)
            restoreToCount(saved)
            val fill = RevealTimeline.starFill.at(t)
            if (fill > 0f) {
                paint.reset()
                paint.color = colors.star
                paint.alpha = (fill * 255).toInt()
                drawRect(bounds, paint)
            }
        }
    }

    /** The white gloss three medals wide, only on what is already drawn in this layer. */
    private fun gleam(
        canvas: Canvas,
        across: Float,
        side: Float,
    ) {
        val wide = side * 3
        val center = (side - wide) * across / 100f + wide / 2
        val dx = 0.927f
        val dy = 0.375f
        val half = (wide * dx + side * dy) / 2
        val stops = floatArrayOf(0.41f, 0.45f, 0.48f, 0.51f, 0.54f, 0.57f, 0.59f, 0.605f, 0.62f)
        val strengths = floatArrayOf(0f, 0.3f, 0.95f, 0.95f, 0.3f, 0f, 0f, 0.6f, 0f)
        val shades =
            IntArray(strengths.size) { (colors.flash and 0x00FFFFFF) or ((strengths[it] * 255).toInt() shl 24) }
        paint.reset()
        paint.shader =
            LinearGradient(
                center - dx * half,
                side / 2 - dy * half,
                center + dx * half,
                side / 2 + dy * half,
                shades,
                stops,
                Shader.TileMode.CLAMP,
            )
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        canvas.drawRect(0f, 0f, side, side, paint)
        paint.xfermode = null
    }

    private fun readConfetti(): List<Piece> {
        val list =
            context.assets
                .open("art/reveal/confetti.json")
                .bufferedReader()
                .use { JSONArray(it.readText()) }
        return (0 until list.length()).map { index ->
            val item = list.getJSONObject(index)

            fun number(key: String) = item.getDouble(key).toFloat()
            Piece(
                shape = item.getString("shape"),
                width = number("width"),
                height = number("height"),
                color = item.getString(if (dark) "colorDark" else "colorLight").toColorInt(),
                path =
                    ConfettiPath(
                        number("x"),
                        number("swayX"),
                        number("up"),
                        number("fall"),
                        number("rotation"),
                        number("delay"),
                    ),
            )
        }
    }
}
