package ph.lakbay.medals.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ph.lakbay.medals.ui.components.ButtonKind
import ph.lakbay.medals.ui.components.Heading
import ph.lakbay.medals.ui.components.Icon
import ph.lakbay.medals.ui.components.IconAction
import ph.lakbay.medals.ui.components.LakbayButton
import ph.lakbay.medals.ui.components.SheetSurface
import ph.lakbay.medals.ui.components.Spinner
import ph.lakbay.medals.ui.theme.FixedColors
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Space

private const val SCRIM_ALPHA = 0.7f

/** Everything outside the square is greyed out, and pink corners mark it (design section 6.6). */
@Composable
fun ScanWindow(
    left: Float,
    top: Float,
    size: Float,
    modifier: Modifier = Modifier,
) {
    val accent = LakbayTheme.colors.accent
    Canvas(modifier.fillMaxSize()) {
        val radius = CornerRadius(16.dp.toPx())
        val shade =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(
                    androidx.compose.ui.geometry
                        .Rect(Offset.Zero, this@Canvas.size),
                )
                addRoundRect(RoundRect(left, top, left + size, top + size, radius))
            }
        drawPath(shade, FixedColors.scanner.copy(alpha = SCRIM_ALPHA))

        val gap = 10.dp.toPx()
        val arm = 44.dp.toPx()
        val bend = radius.x + gap
        val line = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
        val outer = Offset(left - gap, top - gap)
        val side = size + gap * 2
        // One corner, drawn four times by turning it about the middle of the square.
        for (quarter in 0 until 4) {
            val corner =
                Path().apply {
                    moveTo(outer.x, outer.y + arm)
                    lineTo(outer.x, outer.y + bend)
                    quadraticTo(outer.x, outer.y, outer.x + bend, outer.y)
                    lineTo(outer.x + arm, outer.y)
                }
            val middle = Offset(outer.x + side / 2, outer.y + side / 2)
            drawContext.canvas.save()
            drawContext.transform.rotate(quarter * 90f, middle)
            drawPath(corner, accent, style = line)
            drawContext.canvas.restore()
        }
    }
}

/** Close, the title, the flashlight and one line of help, shown once a code has been found. */
@Composable
fun ScanHeader(
    caption: String,
    torchOn: Boolean,
    onTorch: (() -> Unit)?,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.m, vertical = Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", "Close scanner", onClose, color = FixedColors.onScanner)
            Heading(
                "Scan QR code",
                Modifier.weight(1f),
                style = LakbayType.titleMd.copy(fontSize = 22.sp, lineHeight = 28.sp, color = FixedColors.onScanner),
                align = TextAlign.Center,
            )
            if (onTorch == null) {
                Box(Modifier.size(48.dp))
            } else {
                IconAction(
                    "flashlight",
                    if (torchOn) "Turn off flashlight" else "Turn on flashlight",
                    onTorch,
                    color = if (torchOn) LakbayTheme.colors.accent else FixedColors.onScanner,
                )
            }
        }
        Text(
            caption,
            Modifier.fillMaxWidth().padding(top = Space.l, start = Space.l, end = Space.l),
            style = LakbayType.body,
            color = FixedColors.onScanner,
            textAlign = TextAlign.Center,
        )
    }
}

/** The sheet under the camera: what is happening and what to do. A null [icon] shows the spinner. */
@Composable
fun ScanSheet(
    icon: String?,
    title: String,
    body: String?,
    button: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.MAIN,
) {
    val colors = LakbayTheme.colors
    SheetSurface(modifier) {
        Column(Modifier.navigationBarsPadding()) {
            Row(
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (icon == null) {
                    Spinner(colors.textPrimary, Modifier.size(28.dp))
                } else {
                    Icon(icon, colors.textPrimary, size = 28.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Heading(title, style = LakbayType.titleMd)
                    if (body != null) Text(body, style = LakbayType.body, color = colors.textSecondary)
                }
            }
            LakbayButton(button, onButton, Modifier.fillMaxWidth().padding(top = Space.l), kind = kind)
        }
    }
}

/** Shown instead of the camera when it, or the location, is not allowed. It follows the mode. */
@Composable
fun ScanBlocked(
    title: String,
    body: String,
    onSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LakbayTheme.colors
    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        IconAction("close", "Close scanner", onClose, Modifier.padding(start = Space.m, top = Space.xs))
        Column(
            Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = Space.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            Icon("camera-off", colors.textSecondary, size = 72.dp)
            Heading(
                title,
                style = LakbayType.titleMd.copy(fontSize = 26.sp, lineHeight = 32.sp),
                align = TextAlign.Center,
            )
            Text(body, style = LakbayType.body, color = colors.textSecondary, textAlign = TextAlign.Center)
            LakbayButton("Open settings", onSettings, Modifier.fillMaxWidth())
        }
    }
}
