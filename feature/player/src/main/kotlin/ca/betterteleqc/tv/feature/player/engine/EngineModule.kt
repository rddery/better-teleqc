package ca.betterteleqc.tv.feature.player.engine

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class EngineModule {
    @Binds
    abstract fun playbackEngineFactory(impl: ExoPlaybackEngineFactory): PlaybackEngineFactory
}
