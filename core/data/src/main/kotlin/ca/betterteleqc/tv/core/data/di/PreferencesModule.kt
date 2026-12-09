package ca.betterteleqc.tv.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import ca.betterteleqc.tv.core.data.personal.PlaybackPreferencesRepository
import ca.betterteleqc.tv.core.data.preferences.DataStorePlaybackPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PreferencesModule {
    @Binds
    abstract fun playbackPreferencesRepository(
        impl: DataStorePlaybackPreferencesRepository,
    ): PlaybackPreferencesRepository

    companion object {
        private const val FILE_NAME = "playback_preferences"

        // One DataStore instance per file for the whole process, hence the singleton.
        @Provides
        @Singleton
        fun preferencesDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> = PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(FILE_NAME) }
    }
}
