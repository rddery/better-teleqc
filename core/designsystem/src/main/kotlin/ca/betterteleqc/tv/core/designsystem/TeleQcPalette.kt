package ca.betterteleqc.tv.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Raw palette. Dark, high-contrast and deliberately not the broadcaster's branding (the app must not look
 * official). Text on [Background] and [Surface] is ≥ 7:1 for reading at 3 m.
 */
object TeleQcPalette {
    val Background = Color(0xFF0B0E14)
    val Surface = Color(0xFF161B26)
    val SurfaceVariant = Color(0xFF222A38)
    val OnSurface = Color(0xFFF2F4F8)
    val OnSurfaceVariant = Color(0xFFB4BCCB)
    val Accent = Color(0xFF4DA3FF)
    val OnAccent = Color(0xFF051221)
    val Focus = Color(0xFFFFFFFF)
    val Live = Color(0xFFE5484D)
    val Error = Color(0xFFFF8A80)
    val Scrim = Color(0xCC0B0E14)
}
