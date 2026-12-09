package ca.betterteleqc.tv.feature.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Simple 24x24 glyphs for the controls (material-icons is not a dependency), drawn from SVG path data. */
internal object PlayerIcons {
    val Play = icon("Play", "M8 5v14l11-7z")
    val Pause = icon("Pause", "M6 19h4V5H6v14zm8-14v14h4V5h-4z")
    val Rewind = icon("Rewind", "M11 18V6l-8.5 6 8.5 6zm.5-6l8.5 6V6l-8.5 6z")
    val Forward = icon("Forward", "M4 18l8.5-6L4 6v12zm9-12v12l8.5-6L13 6z")
    val Next = icon("Next", "M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z")
    val Check = icon("Check", "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z")
    val Captions =
        icon(
            "Captions",
            "M19 4H5c-1.11 0-2 .9-2 2v12c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm-8 7H9.5v-.5h-2v3h2V13" +
                "H11v1c0 .55-.45 1-1 1H7c-.55 0-1-.45-1-1v-4c0-.55.45-1 1-1h3c.55 0 1 .45 1 1v1zm7 0h-1.5v-.5h-2v3h2" +
                "V13H18v1c0 .55-.45 1-1 1h-3c-.55 0-1-.45-1-1v-4c0-.55.45-1 1-1h3c.55 0 1 .45 1 1v1z",
        )

    private const val VIEWPORT = 24f

    private fun icon(
        name: String,
        pathData: String,
    ): ImageVector =
        ImageVector
            .Builder(name, 24.dp, 24.dp, VIEWPORT, VIEWPORT)
            .addPath(addPathNodes(pathData), fill = SolidColor(Color.Black))
            .build()
}
