package ca.betterteleqc.tv.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale (dp on the 960×540 TV canvas). */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Focus treatment shared by every focusable card: scale up and a white border, visible at 3 m. */
object FocusStyle {
    const val CARD_SCALE = 1.08f
    const val BUTTON_SCALE = 1.05f
    val borderWidth: Dp = 3.dp

    /** Space kept between a focused element and the edge of the list scrolling it into view. */
    val scrollMargin: Dp = 32.dp
}
