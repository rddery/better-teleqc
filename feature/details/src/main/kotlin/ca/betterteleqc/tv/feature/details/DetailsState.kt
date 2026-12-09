package ca.betterteleqc.tv.feature.details

import ca.betterteleqc.tv.core.model.LoadState
import ca.betterteleqc.tv.core.model.Playable
import ca.betterteleqc.tv.core.model.Product
import ca.betterteleqc.tv.core.model.Tile
import ca.betterteleqc.tv.core.model.VideoRef

/** Everything the page draws once the product is loaded. */
data class DetailsContent(
    val product: Product,
    /** Null when there is nothing to play (hero without video and nothing to resume). */
    val primary: PrimaryAction?,
    val isFavorite: Boolean,
    /** Series only. */
    val selectedSeason: Int?,
    /** Episodes of [selectedSeason], progress bars included; null for films. */
    val episodes: LoadState<List<Tile>>?,
)

/** The main button: play the hero, or resume the episode (or film) that was started. */
data class PrimaryAction(
    val playable: Playable,
    val resume: ResumePoint?,
    /** CMS label of the hero ("Regarder S1 Épisode 1"), used when there is nothing to resume. */
    val heroLabel: String?,
) {
    val video: VideoRef get() = playable.video
}

data class ResumePoint(
    val seasonNumber: Int?,
    val episodeNumber: Int?,
)
