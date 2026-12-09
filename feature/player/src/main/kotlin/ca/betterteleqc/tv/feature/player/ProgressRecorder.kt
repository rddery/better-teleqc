package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.PlaybackProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Reads the resume position and saves watch progress of one [PlayerRoute]. Saves run in the application scope so
 * they finish after the player screen is gone. Live and unknown durations are never saved.
 */
internal class ProgressRecorder(
    private val route: PlayerRoute,
    private val repository: ProgressRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    /** Where to start: a bit before the saved position, 0 if it was finished, null for live or nothing saved. */
    suspend fun resumePositionMs(): Long? {
        val saved = if (route.isLive) null else repository.observe(route.videoId).first()
        return saved?.let {
            if (it.isFinished) 0 else (it.position - RESUME_REWIND).inWholeMilliseconds.coerceAtLeast(0)
        }
    }

    fun save(
        positionMs: Long,
        durationMs: Long,
    ) {
        val playable = route.toPlayable() ?: return
        if (durationMs <= 0) return
        val progress =
            PlaybackProgress(
                video = playable.video,
                title = playable.title,
                position = positionMs.coerceIn(0, durationMs).milliseconds,
                duration = durationMs.milliseconds,
                updatedAt = clock.instant(),
                productSlug = playable.productSlug,
                subtitle = playable.subtitle,
                seasonNumber = playable.seasonNumber,
                episodeNumber = playable.episodeNumber,
                imageUrl = playable.imageUrl,
            )
        scope.launch { repository.save(progress) }
    }

    private companion object {
        val RESUME_REWIND = 5.seconds
    }
}
