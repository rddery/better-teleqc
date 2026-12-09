package ca.betterteleqc.tv.feature.player

import ca.betterteleqc.tv.core.data.personal.ProgressRepository
import ca.betterteleqc.tv.core.model.PlaybackProgress
import ca.betterteleqc.tv.core.testing.FakeProgressRepository

/** A [FakeProgressRepository] that also records every save, in order. */
class RecordingProgressRepository(
    private val delegate: FakeProgressRepository = FakeProgressRepository(),
) : ProgressRepository by delegate {
    val items get() = delegate.items
    val saves = mutableListOf<PlaybackProgress>()

    override suspend fun save(progress: PlaybackProgress) {
        saves += progress
        delegate.save(progress)
    }
}
