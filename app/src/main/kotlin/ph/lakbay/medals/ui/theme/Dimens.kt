package ph.lakbay.medals.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.ui.unit.dp

/** Spacing and side margins (design section 2.3). */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp

    val formMargin = xxl
    val gridMargin = xl
    val mapMargin = l
}

/** Corner radii (design section 2.3). */
object Corners {
    val field = 10.dp
    val control = 12.dp
    val card = 16.dp
    val sheet = 20.dp
}

/** Durations in milliseconds and their curves (design section 2.4). */
object Motion {
    const val PRESS_MS = 120
    const val TOAST_IN_MS = 240
    const val TOAST_OUT_MS = 160
    const val FLIP_MS = 700
    const val PULSE_MS = 1600
    const val SPINNER_MS = 1000
    const val TAB_MS = 220
    const val PAGE_IN_MS = 300
    const val PAGE_OUT_MS = 220
    const val SHEET_MS = 280

    val press = EaseOut
    val smooth = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val toastIn = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val toastOut = EaseIn
    val flip = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)
    val pulse = EaseInOut
}
