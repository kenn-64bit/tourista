package ph.lakbay.medals.ui.components

import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Motion
import ph.lakbay.medals.ui.theme.Space

/** A bottom sheet (design section 5.9): flat, rounded on top, with a violet edge in dark mode. */
@Composable
fun SheetSurface(
    modifier: Modifier = Modifier,
    top: Dp = Space.xxl,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LakbayTheme.colors
    val shape = RoundedCornerShape(topStart = Corners.sheet, topEnd = Corners.sheet)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.background)
            .drawWithContent {
                drawContent()
                colors.sheetEdge?.let { edge ->
                    val radius = Corners.sheet.toPx()
                    clipRect(bottom = radius) {
                        drawRoundRect(
                            edge,
                            Offset(0f, 0.5.dp.toPx()),
                            Size(size.width, size.height + radius),
                            CornerRadius(radius),
                            style = Stroke(1.dp.toPx()),
                        )
                    }
                }
            }.padding(start = Space.xl, end = Space.xl, top = top, bottom = Space.xl),
        content = content,
    )
}

private const val DIALOG_FROM = 0.94f

/** A sheet over the scrim that keeps focus. The close button or Back closes it; tapping outside does not. */
@Composable
fun LakbayDialog(
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val still = reducedMotion()
    val enter = remember { Animatable(if (still) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            if (!still) enter.animateTo(0f, tween(Motion.PAGE_OUT_MS, easing = Motion.smooth))
            onClose()
            // Still here a frame later means closing was refused, as while something is saving.
            withFrameNanos {}
            withFrameNanos {}
            enter.snapTo(1f)
        }
    }
    Dialog(
        onDismissRequest = close,
        properties =
            DialogProperties(
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        // The scrim is drawn here, so the window's own dimming is switched off.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            // Lets the scrim reach behind the system bars too.
            window?.let { WindowCompat.enableEdgeToEdge(it) }
            // Without this the system paints an opaque black bar over the scrim.
            window?.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        LaunchedEffect(Unit) { enter.animateTo(1f, tween(Motion.SHEET_MS, easing = Motion.smooth)) }
        val scrim = LakbayTheme.colors.scrim
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(scrim, alpha = enter.value) }
                .statusBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val arrive =
                Modifier.graphicsLayer {
                    alpha = enter.value
                    scaleX = DIALOG_FROM + (1f - DIALOG_FROM) * enter.value
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
            SheetSurface(arrive) {
                Box(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
                    Column(Modifier.verticalScroll(rememberScrollState()), content = content)
                    IconAction("close", "Close", close, Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

enum class NavItem(
    val label: String,
    val icon: String,
) {
    MAP("Map", "nav-map"),
    MEDALS("Medals", "nav-medals"),

    /** Opens the scanner; it is never the active item. */
    SCAN("Scan", "scan-qr"),
    PROFILE("Profile", "nav-profile"),
}

private const val PILL_ALPHA = 0.14f
private const val PILL_BOUNCE = 0.65f
private const val ICON_POP = 1.12f

/** The bottom navigation bar (design section 5.3): 64 of content above the system gesture area. */
@Composable
fun LakbayNavBar(
    active: NavItem,
    onPick: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LakbayTheme.colors
    val still = reducedMotion()
    // Where the pill sits, counted in items.
    val at by animateFloatAsState(
        active.ordinal.toFloat(),
        if (still) snap() else spring(PILL_BOUNCE, Spring.StiffnessMediumLow),
        label = "pill",
    )
    Column(modifier.fillMaxWidth().background(colors.background)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val item = size.width / NavItem.entries.size
                    val pill = Size(64.dp.toPx(), 32.dp.toPx())
                    drawRoundRect(
                        colors.textLink.copy(alpha = PILL_ALPHA),
                        Offset(item * (at + 0.5f) - pill.width / 2, 9.dp.toPx()),
                        pill,
                        CornerRadius(pill.height / 2),
                    )
                }.navigationBarsPadding(),
        ) {
            for (item in NavItem.entries) {
                val on = item == active
                val color by animateColorAsState(
                    if (on) colors.textLink else colors.textSecondary,
                    if (still) snap() else tween(Motion.TAB_MS),
                    label = "item",
                )
                val pop by animateFloatAsState(
                    if (on) ICON_POP else 1f,
                    if (still) snap() else spring(PILL_BOUNCE, Spring.StiffnessMedium),
                    label = "pop",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .focusRing()
                        .clickable(role = if (item == NavItem.SCAN) Role.Button else Role.Tab) { onPick(item) }
                        .semantics { selected = on }
                        .padding(top = 12.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SvgArt(
                        "icons/${item.icon}${if (on) "-active" else ""}",
                        26.dp,
                        Modifier.graphicsLayer {
                            scaleX = pop
                            scaleY = pop
                        },
                        tint = color,
                        hole = colors.background,
                    )
                    Text(
                        item.label,
                        style = if (on) LakbayType.nav.copy(fontWeight = FontWeight.Bold) else LakbayType.nav,
                        color = color,
                    )
                }
            }
        }
    }
}

/** A page title that screen readers announce as a heading. */
@Composable
fun Heading(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = LakbayType.titleLg,
    align: androidx.compose.ui.text.style.TextAlign? = null,
) {
    Text(
        text,
        modifier.semantics { heading() },
        style = style,
        // A style that names its own color keeps it, as on the scanner.
        color = style.color.takeOrElse { LakbayTheme.colors.textPrimary },
        textAlign = align,
    )
}
