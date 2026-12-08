package ca.betterteleqc.tv.core.designsystem

import androidx.compose.ui.unit.dp

/**
 * TV overscan safe area: 5% of the 960x540 dp TV canvas on each side. Keep text and focusable
 * content inside it; let rails extend to the screen edge and apply this as content padding.
 */
object TvSafeArea {
    val horizontal = 48.dp
    val vertical = 27.dp
}
