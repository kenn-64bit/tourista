package ph.lakbay.medals.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Xml
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withTranslation
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.foundation.Canvas as ComposeCanvas

/** The ink color of the design's one-color icons. A tint replaces it. */
private const val INK = "#030303"

/** Marks a hole in a filled icon. It takes the color of whatever is behind the icon. */
private const val HOLE = "#F9F6EE"

private class Shape(
    val path: Path,
    val fill: Int?,
    val stroke: Int?,
    val strokeWidth: Float,
    val cap: Paint.Cap,
    val join: Paint.Join,
)

/** One of the design's drawings, read from `assets/art`. Only the SVG features those files use are understood. */
class SvgDrawing private constructor(
    val viewBox: RectF,
    private val shapes: List<Shape>,
) {
    fun draw(
        canvas: Canvas,
        width: Float,
        tint: Int? = null,
        hole: Int? = null,
    ) {
        val scale = width / viewBox.width()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.withTranslation {
            scale(scale, scale)
            translate(-viewBox.left, -viewBox.top)
            for (shape in shapes) {
                shape.fill?.let {
                    paint.style = Paint.Style.FILL
                    paint.color = recolor(it, tint, hole)
                    drawPath(shape.path, paint)
                }
                shape.stroke?.let {
                    paint.style = Paint.Style.STROKE
                    paint.color = recolor(it, tint, hole)
                    paint.strokeWidth = shape.strokeWidth
                    paint.strokeCap = shape.cap
                    paint.strokeJoin = shape.join
                    drawPath(shape.path, paint)
                }
            }
        }
    }

    private fun recolor(
        color: Int,
        tint: Int?,
        hole: Int?,
    ) = when {
        tint != null && color == INK.toColorInt() -> tint
        hole != null && color == HOLE.toColorInt() -> hole
        else -> color
    }

    fun toBitmap(width: Int): Bitmap {
        val height = (width * viewBox.height() / viewBox.width()).toInt().coerceAtLeast(1)
        val bitmap = createBitmap(width.coerceAtLeast(1), height)
        draw(Canvas(bitmap), width.toFloat())
        return bitmap
    }

    companion object {
        private val cache = ConcurrentHashMap<String, SvgDrawing>()

        fun load(
            context: Context,
            name: String,
        ): SvgDrawing =
            cache.getOrPut(name) {
                context.assets.open("art/$name.svg").use { stream ->
                    val parser = Xml.newPullParser().apply { setInput(stream, "UTF-8") }
                    read(parser)
                }
            }

        private fun read(parser: XmlPullParser): SvgDrawing {
            var viewBox = RectF()
            val shapes = mutableListOf<Shape>()
            val styles = ArrayDeque<Map<String, String>>()
            val matrices = ArrayDeque<Matrix>()
            var event = parser.next()
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val own =
                        (0 until parser.attributeCount).associate {
                            parser.getAttributeName(it) to
                                parser.getAttributeValue(it)
                        }
                    val style = (styles.lastOrNull().orEmpty()) + own.filterKeys { it in INHERITED }
                    val opacity =
                        (styles.lastOrNull()?.get("opacity")?.toFloat() ?: 1f) * (own["opacity"]?.toFloat() ?: 1f)
                    if (parser.name == "svg") {
                        val box = numbers(own.getValue("viewBox"))
                        viewBox = RectF(box[0], box[1], box[0] + box[2], box[1] + box[3])
                    }
                    val matrix = Matrix(matrices.lastOrNull() ?: Matrix())
                    own["transform"]?.let { matrix.preConcat(transform(it, own["transform-origin"], viewBox)) }
                    styles.addLast(style + ("opacity" to opacity.toString()))
                    matrices.addLast(matrix)
                    outline(parser.name, own)?.let { shapes += shape(it, matrix, style, opacity) }
                } else if (event == XmlPullParser.END_TAG) {
                    styles.removeLast()
                    matrices.removeLast()
                }
                event = parser.next()
            }
            return SvgDrawing(viewBox, shapes)
        }

        private val INHERITED = setOf("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin")

        private fun shape(
            path: Path,
            matrix: Matrix,
            style: Map<String, String>,
            opacity: Float,
        ): Shape {
            path.transform(matrix)

            fun paint(value: String?): Int? {
                if (value == null || value == "none" || !value.startsWith("#")) return null
                val color =
                    (
                        if (value.length ==
                            4
                        ) {
                            value.drop(1).map { "$it$it" }.joinToString("", "#")
                        } else {
                            value
                        }
                    ).toColorInt()
                return Color(color).copy(alpha = opacity).toArgb()
            }
            return Shape(
                path = path,
                fill = paint(style["fill"] ?: "#000000"),
                stroke = paint(style["stroke"]),
                strokeWidth = (style["stroke-width"]?.toFloat() ?: 1f) * matrix.mapRadius(1f),
                cap = if (style["stroke-linecap"] == "round") Paint.Cap.ROUND else Paint.Cap.BUTT,
                join = if (style["stroke-linejoin"] == "round") Paint.Join.ROUND else Paint.Join.MITER,
            )
        }

        private fun numbers(text: String) =
            Regex("-?(\\d+(\\.\\d+)?|\\.\\d+)")
                .findAll(text)
                .map {
                    it.value.toFloat()
                }.toList()

        private fun outline(
            tag: String,
            a: Map<String, String>,
        ): Path? {
            fun n(key: String) = a[key]?.toFloat() ?: 0f
            val path = Path()
            when (tag) {
                "path" -> {
                    return Path(PathParser().parsePathString(a.getValue("d")).toPath().asAndroidPath())
                }

                "circle" -> {
                    path.addCircle(n("cx"), n("cy"), n("r"), Path.Direction.CW)
                }

                "ellipse" -> {
                    val box = RectF(n("cx") - n("rx"), n("cy") - n("ry"), n("cx") + n("rx"), n("cy") + n("ry"))
                    path.addOval(box, Path.Direction.CW)
                }

                "rect" -> {
                    val box = RectF(n("x"), n("y"), n("x") + n("width"), n("y") + n("height"))
                    path.addRoundRect(box, n("rx"), n("rx"), Path.Direction.CW)
                }

                "polygon" -> {
                    val p = numbers(a.getValue("points"))
                    path.moveTo(p[0], p[1])
                    for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
                    path.close()
                }

                else -> {
                    return null
                }
            }
            return path
        }

        private fun transform(
            text: String,
            origin: String?,
            viewBox: RectF,
        ): Matrix {
            val result = Matrix()
            val center = origin == "center"
            if (center) result.preTranslate(viewBox.centerX(), viewBox.centerY())
            for (part in Regex("(\\w+)\\(([^)]*)\\)").findAll(text)) {
                val v = numbers(part.groupValues[2])
                when (part.groupValues[1]) {
                    "translate" -> result.preTranslate(v[0], v.getOrElse(1) { 0f })
                    "scale" -> result.preScale(v[0], v.getOrElse(1) { v[0] })
                    "rotate" -> result.preRotate(v[0], v.getOrElse(1) { 0f }, v.getOrElse(2) { 0f })
                }
            }
            if (center) result.preTranslate(-viewBox.centerX(), -viewBox.centerY())
            return result
        }
    }
}

/** Shows a drawing from `assets/art` at [width]. Its height follows the drawing. */
@Composable
fun SvgArt(
    name: String,
    width: Dp,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    description: String? = null,
    hole: Color? = null,
) {
    val context = LocalContext.current
    val art = remember(name) { SvgDrawing.load(context, name) }
    val height = width * (art.viewBox.height() / art.viewBox.width())
    val spoken = if (description == null) modifier else modifier.semantics { contentDescription = description }
    ComposeCanvas(spoken.size(width, height)) {
        drawIntoCanvas { art.draw(it.nativeCanvas, size.width, tint?.toArgb(), hole?.toArgb()) }
    }
}

/** One of the 24 dp line icons, in [color]. */
@Composable
fun Icon(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) = SvgArt("icons/$name", size, modifier, tint = color)
