package ca.betterteleqc.tv.feature.player.engine

import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrackMappingTest {
    @Test
    fun languagesAreNamedInFrench() {
        assertThat(languageName("fr")).isEqualTo("Français")
        assertThat(languageName("en")).isEqualTo("Anglais")
        assertThat(languageName("es-MX")).isEqualTo("Espagnol")
        assertThat(languageName(null)).isNull()
        assertThat(languageName(C.LANGUAGE_UNDETERMINED)).isNull()
    }

    @Test
    fun textTracksAndCaptions() {
        assertThat(describeText("fr", null, C.ROLE_FLAG_SUBTITLE))
            .isEqualTo(TrackDescription("Français", isAccessibility = false, isDescribed = false))
        assertThat(describeText("fr", null, C.ROLE_FLAG_CAPTION))
            .isEqualTo(TrackDescription("Français (malentendants)", isAccessibility = true, isDescribed = false))
        assertThat(describeText("en", "x", C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND).label)
            .isEqualTo("Anglais (malentendants)")
        assertThat(describeText(null, "Sous-titres FR", 0).label).isEqualTo("Sous-titres FR")
        assertThat(describeText(null, null, 0).label).isEqualTo("Sous-titres")
    }

    @Test
    fun audioTracksAndDescribedVideo() {
        assertThat(describeAudio("fr", null, 0))
            .isEqualTo(TrackDescription("Français", isAccessibility = false, isDescribed = false))
        assertThat(describeAudio("fr", null, C.ROLE_FLAG_DESCRIBES_VIDEO))
            .isEqualTo(TrackDescription("Vidéodescription", isAccessibility = true, isDescribed = true))
        assertThat(describeAudio("fr", "Français - Descriptive audio", 0).label).isEqualTo("Vidéodescription")
        assertThat(describeAudio("fr", "Vidéo description", 0).isDescribed).isTrue()
        assertThat(describeAudio(null, null, 0).label).isEqualTo("Audio")
    }

    @Test
    fun qualityCapsBecomeMaxVideoHeights() {
        fun height(cap: QualityCap) =
            TrackSelectionParameters.DEFAULT
                .buildUpon()
                .applyQuality(cap)
                .build()
                .maxVideoHeight
        assertThat(height(QualityCap.Auto)).isEqualTo(Int.MAX_VALUE)
        assertThat(height(QualityCap.Max720p)).isEqualTo(720)
        assertThat(height(QualityCap.Max480p)).isEqualTo(480)
    }

    @Test
    fun preferencesBecomeTrackSelectionParameters() {
        val on =
            TrackSelectionParameters.DEFAULT
                .buildUpon()
                .applyPreferences(PlaybackPreferences(true, "fr", true, QualityCap.Max720p))
                .build()
        assertThat(on.disabledTrackTypes).doesNotContain(C.TRACK_TYPE_TEXT)
        assertThat(on.preferredTextLanguages).containsExactly("fr")
        assertThat(on.preferredAudioLanguages).containsExactly("fr")
        assertThat(on.preferredAudioRoleFlags).isEqualTo(C.ROLE_FLAG_DESCRIBES_VIDEO)
        assertThat(on.maxVideoHeight).isEqualTo(720)

        val off =
            TrackSelectionParameters.DEFAULT
                .buildUpon()
                .applyPreferences(PlaybackPreferences(subtitlesEnabled = false))
                .build()
        assertThat(off.disabledTrackTypes).contains(C.TRACK_TYPE_TEXT)
        assertThat(off.preferredAudioRoleFlags).isEqualTo(0)
    }
}
