package ph.lakbay.medals.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.Motion

private fun animationsOff(context: Context) =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** True when the person has turned animations off (design section 6.8). */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember { animationsOff(context) }
}

/**
 * Drives [press] from 0 (resting) to 1 (held) and back with a small spring. A quick tap still shows the whole press.
 */
suspend fun followPresses(
    source: InteractionSource,
    press: Animatable<Float, *>,
    still: () -> Boolean,
) = coroutineScope {
    var down: Job? = null
    source.interactions.collect { interaction ->
        if (interaction is PressInteraction.Press) {
            down =
                launch {
                    if (still()) {
                        press.snapTo(
                            1f,
                        )
                    } else {
                        press.animateTo(1f, tween(Motion.PRESS_MS, easing = Motion.press))
                    }
                }
        } else if (interaction is PressInteraction.Release || interaction is PressInteraction.Cancel) {
            val pressing = down
            launch {
                pressing?.join()
                if (still()) press.snapTo(0f) else press.animateTo(0f, spring(PRESS_BOUNCE, Spring.StiffnessMediumLow))
            }
        }
    }
}

private const val PRESS_BOUNCE = 0.55f
private const val PRESS_SHRINK = 0.04f
private const val PRESS_DIM = 0.22f

/** Replaces Material's ripple for everything that is not a raised button: it shrinks a little and dims. */
object PressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)

    override fun hashCode() = 0

    override fun equals(other: Any?) = other === this
}

private class PressNode(
    private val source: InteractionSource,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val press = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch { followPresses(source, press) { animationsOff(currentValueOf(LocalContext)) } }
    }

    override fun ContentDrawScope.draw() {
        val held = press.value
        if (held == 0f) {
            drawContent()
            return
        }
        val dim = Paint().apply { alpha = 1f - PRESS_DIM * held.coerceIn(0f, 1f) }
        val shrink = if (animationsOff(currentValueOf(LocalContext))) 1f else 1f - PRESS_SHRINK * held
        drawIntoCanvas { it.saveLayer(size.toRect(), dim) }
        scale(shrink, pivot = Offset(size.width / 2, size.height / 2)) { this@draw.drawContent() }
        drawIntoCanvas { it.restore() }
    }
}

/** True inside a screen that is on its way out. It must not react to Back, taps or the camera. */
val LocalLeaving = compositionLocalOf { false }

private fun Modifier.ignoreTouches(ignore: Boolean) =
    if (!ignore) {
        this
    } else {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
    }

private val NO_CHANGE = ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)

private fun <T> pageIn() = tween<T>(Motion.PAGE_IN_MS, easing = Motion.smooth)

private fun <T> pageOut() = tween<T>(Motion.PAGE_OUT_MS, easing = Motion.smooth)

private const val BEHIND = 4
private const val NUDGE = 10

/**
 * Screens that open over one another. A deeper one slides in from the right, or rises from the bottom when [rises],
 * and leaves the same way on the way back. Screens of the same depth cross-fade.
 */
@Composable
fun <T> PageTransition(
    target: T,
    depth: (T) -> Int,
    modifier: Modifier = Modifier,
    key: (T) -> Any? = { it },
    rises: (T) -> Boolean = { false },
    content: @Composable (T) -> Unit,
) {
    val still = reducedMotion()
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = key,
        label = "page",
        transitionSpec = {
            val from = depth(initialState)
            val to = depth(targetState)
            val change =
                when {
                    still -> {
                        NO_CHANGE
                    }

                    to > from && rises(targetState) -> {
                        slideInVertically(pageIn()) { it } togetherWith fadeOut(pageIn(), targetAlpha = 1f)
                    }

                    to < from && rises(initialState) -> {
                        fadeIn(pageOut(), initialAlpha = 1f) togetherWith slideOutVertically(pageOut()) { it }
                    }

                    to > from -> {
                        slideInHorizontally(pageIn()) { it } togetherWith
                            slideOutHorizontally(pageIn()) { -it / BEHIND } + fadeOut(pageIn())
                    }

                    to < from -> {
                        slideInHorizontally(pageOut()) { -it / BEHIND } + fadeIn(pageOut()) togetherWith
                            slideOutHorizontally(pageOut()) { it }
                    }

                    else -> {
                        fadeIn(pageIn()) togetherWith fadeOut(pageOut())
                    }
                }
            // The deeper screen stays on top, both arriving and leaving.
            ContentTransform(change.targetContentEnter, change.initialContentExit, to.toFloat(), sizeTransform = null)
        },
    ) { shown ->
        Screen(transition.targetState != transition.currentState && shown != target) { content(shown) }
    }
}

/**
 * Panes side by side, such as tabs: the new one fades in with a short slide from the side it sits on. [instant]
 * names changes that must not animate.
 */
@Composable
fun <T> TabTransition(
    target: T,
    order: (T) -> Int,
    modifier: Modifier = Modifier,
    key: (T) -> Any? = { it },
    instant: (from: T, to: T) -> Boolean = { _, _ -> false },
    content: @Composable (T) -> Unit,
) {
    val still = reducedMotion()
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = key,
        label = "tab",
        transitionSpec = {
            if (still || instant(initialState, targetState)) {
                NO_CHANGE
            } else {
                val side = order(targetState).compareTo(order(initialState))
                val enter =
                    fadeIn(tween(Motion.TAB_MS, easing = Motion.smooth)) +
                        slideInHorizontally(tween(Motion.TAB_MS, easing = Motion.smooth)) { side * it / NUDGE }
                val exit =
                    fadeOut(tween(Motion.TAB_MS / 2)) +
                        slideOutHorizontally(tween(Motion.TAB_MS, easing = Motion.smooth)) { -side * it / NUDGE }
                ContentTransform(enter, exit, sizeTransform = null)
            }
        },
    ) { shown ->
        Screen(key(shown) != key(target)) { content(shown) }
    }
}

@Composable
private fun Screen(
    leaving: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLeaving provides (leaving || LocalLeaving.current)) {
        Box(Modifier.fillMaxSize().background(LakbayTheme.colors.background).ignoreTouches(leaving)) { content() }
    }
}

/** A bottom sheet that replaces another: the new one slides up as the old one goes down. */
fun sheetChange(still: Boolean): ContentTransform =
    if (still) {
        NO_CHANGE
    } else {
        ContentTransform(
            slideInVertically(tween(Motion.SHEET_MS, easing = Motion.smooth)) { it } +
                fadeIn(tween(Motion.SHEET_MS)),
            slideOutVertically(tween(Motion.SHEET_MS, easing = Motion.smooth)) { it } +
                fadeOut(tween(Motion.SHEET_MS)),
            // The space changes size along with the sheets, so nothing above them jumps at the end.
            sizeTransform = SizeTransform(clip = false) { _, _ -> tween(Motion.SHEET_MS, easing = Motion.smooth) },
        )
    }

/**
 * Part of a sheet that can be put away. It folds up and unfolds from its top edge, so the sheet around it shrinks and
 * grows with it instead of jumping.
 */
@Composable
fun Collapsible(
    open: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val still = reducedMotion()
    val size = tween<IntSize>(Motion.SHEET_MS, easing = Motion.smooth)
    AnimatedVisibility(
        visible = open,
        enter = if (still) EnterTransition.None else expandVertically(size, Alignment.Top) + fadeIn(),
        exit = if (still) ExitTransition.None else shrinkVertically(size, Alignment.Top) + fadeOut(),
    ) {
        Column(content = content)
    }
}
