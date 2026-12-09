package ca.betterteleqc.tv.core.designsystem

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

private val TeleQcColors =
    darkColorScheme(
        primary = TeleQcPalette.Accent,
        onPrimary = TeleQcPalette.OnAccent,
        secondary = TeleQcPalette.SurfaceVariant,
        onSecondary = TeleQcPalette.OnSurface,
        background = TeleQcPalette.Background,
        onBackground = TeleQcPalette.OnSurface,
        surface = TeleQcPalette.Surface,
        onSurface = TeleQcPalette.OnSurface,
        surfaceVariant = TeleQcPalette.SurfaceVariant,
        onSurfaceVariant = TeleQcPalette.OnSurfaceVariant,
        border = TeleQcPalette.Focus,
        error = TeleQcPalette.Error,
        scrim = TeleQcPalette.Scrim,
    )

/**
 * Type scale on the 960×540 dp TV canvas (1 sp = 2 px at 1080p). Nothing a viewer must read is under 12 sp
 * (24 px), the 10-foot minimum. The system sans-serif is used: the broadcaster's font is not licensed.
 */
private val TeleQcTypography =
    Typography(
        displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold),
        headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
        headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    )

private val TeleQcShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(8.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp),
    )

/** App-wide TV theme. */
@Composable
fun TeleQcTheme(content: @Composable () -> Unit) {
    val margin = with(LocalDensity.current) { FocusStyle.scrollMargin.toPx() }
    val scrolling = remember(margin) { MarginBringIntoViewSpec(margin) }
    MaterialTheme(colorScheme = TeleQcColors, typography = TeleQcTypography, shapes = TeleQcShapes) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides scrolling, content = content)
    }
}
