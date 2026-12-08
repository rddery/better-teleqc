package ca.betterteleqc.tv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val TeleQcColors =
    darkColorScheme(
        primary = Color(0xFF2F80ED),
        onPrimary = Color.White,
        background = Color(0xFF05070B),
        onBackground = Color(0xFFECEFF4),
        surface = Color(0xFF121722),
        onSurface = Color(0xFFECEFF4),
    )

/** App-wide TV theme. Typography and spacing tokens land in Phase 4. */
@Composable
fun TeleQcTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TeleQcColors, content = content)
}
