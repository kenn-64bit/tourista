package ph.lakbay.medals.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ph.lakbay.medals.ui.MedalImage
import ph.lakbay.medals.ui.theme.Corners
import ph.lakbay.medals.ui.theme.LakbayTheme
import ph.lakbay.medals.ui.theme.LakbayType
import ph.lakbay.medals.ui.theme.Motion

/** The kinds of toast and how long each stays (design section 5.11). A null time means until closed. */
enum class ToastKind(
    val icon: String?,
    val millis: Long?,
) {
    SUCCESS("success", 6_000L),
    MEDAL(null, 6_000L),
    INFO("info", 4_000L),
    WARNING("warning", null),
    WAITING("waiting", 6_000L),
    ERROR("error", null),
}

class Toast(
    val kind: ToastKind,
    val message: String,
    val action: String? = null,
    val landmarkId: String? = null,
    val onAction: () -> Unit = {},
)

/** One toast at a time. A new one replaces the old one, except that an error stays until it is closed. */
class ToastState {
    var current by mutableStateOf<Toast?>(null)
        private set
    private val waiting = ArrayDeque<Toast>()

    fun show(toast: Toast) {
        if (current?.kind == ToastKind.ERROR) waiting.addLast(toast) else current = toast
    }

    fun dismiss() {
        current = waiting.removeFirstOrNull()
    }
}

/** Place this above the navigation bar or sheet. */
@Composable
fun ToastHost(
    state: ToastState,
    modifier: Modifier = Modifier,
) {
    val toast = state.current
    val still = reducedMotion()
    var held by remember(toast) { mutableStateOf(false) }
    // The timer belongs to the toast on show, never to one that is leaving.
    LaunchedEffect(toast, held) {
        val millis = toast?.kind?.millis
        if (millis != null && !held) {
            delay(millis)
            state.dismiss()
        }
    }
    AnimatedContent(
        targetState = toast,
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter,
        label = "toast",
        transitionSpec = {
            val enter = tween<Float>(Motion.TOAST_IN_MS, easing = Motion.toastIn)
            val exit = tween<Float>(Motion.TOAST_OUT_MS, easing = Motion.toastOut)
            ContentTransform(
                if (still) {
                    EnterTransition.None
                } else {
                    fadeIn(enter) + slideInVertically(tween(Motion.TOAST_IN_MS, easing = Motion.toastIn)) { it / 4 }
                },
                if (still) ExitTransition.None else fadeOut(exit),
                sizeTransform = null,
            )
        },
    ) { shown ->
        if (shown == null) {
            Spacer(Modifier.fillMaxWidth())
        } else {
            ToastRow(shown, state, live = shown === state.current) { held = it }
        }
    }
}

@Composable
private fun ToastRow(
    toast: Toast,
    state: ToastState,
    live: Boolean,
    onHeld: (Boolean) -> Unit,
) {
    val colors = LakbayTheme.colors
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .background(colors.toastBackground, RoundedCornerShape(Corners.control))
            .pointerInput(toast) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onHeld(true)
                    waitForUpOrCancellation()
                    onHeld(false)
                }
            }.semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val landmark = toast.landmarkId
        if (landmark != null) {
            MedalImage(landmark, Modifier.size(36.dp), maxPx = 128)
        } else {
            toast.kind.icon?.let { SvgArt("toast/$it-${if (colors.isDark) "dark" else "light"}", 28.dp) }
        }
        Text(
            toast.message,
            Modifier.weight(1f),
            style = LakbayType.label.copy(fontWeight = FontWeight.Normal),
            color = colors.toastText,
        )
        toast.action?.let {
            LinkButton(
                it,
                {
                    if (live) {
                        state.dismiss()
                        toast.onAction()
                    }
                },
                color = colors.toastAction,
                style = LakbayType.label.copy(fontWeight = FontWeight.Bold),
            )
        }
        Box(
            Modifier
                .size(44.dp)
                .clickable(enabled = live, role = Role.Button) { state.dismiss() }
                .semantics { contentDescription = "Dismiss" },
            contentAlignment = Alignment.Center,
        ) {
            Icon("close", colors.toastText)
        }
    }
}
