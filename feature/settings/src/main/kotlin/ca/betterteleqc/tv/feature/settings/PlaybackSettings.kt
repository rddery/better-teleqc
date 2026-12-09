package ca.betterteleqc.tv.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ca.betterteleqc.tv.core.designsystem.Spacing
import ca.betterteleqc.tv.core.model.PlaybackPreferences
import ca.betterteleqc.tv.core.model.QualityCap

@Composable
internal fun SettingsItem.valueLabel(preferences: PlaybackPreferences): String =
    stringResource(
        when (this) {
            SettingsItem.Subtitles ->
                onOff(preferences.subtitlesEnabled, R.string.settings_on_pl, R.string.settings_off_pl)
            SettingsItem.DescribedVideo ->
                onOff(preferences.describedVideo, R.string.settings_on_f, R.string.settings_off_f)
            SettingsItem.Quality ->
                when (preferences.quality) {
                    QualityCap.Auto -> R.string.settings_quality_auto
                    QualityCap.Max720p -> R.string.settings_quality_720
                    QualityCap.Max480p -> R.string.settings_quality_480
                }
            SettingsItem.Autoplay -> onOff(preferences.autoplayNext, R.string.settings_on_m, R.string.settings_off_m)
            else -> error("$this is not a playback setting")
        },
    )

@StringRes
private fun onOff(
    on: Boolean,
    @StringRes onRes: Int,
    @StringRes offRes: Int,
): Int = if (on) onRes else offRes

private fun SettingsItem.description(): Int =
    when (this) {
        SettingsItem.Subtitles -> R.string.settings_subtitles_description
        SettingsItem.DescribedVideo -> R.string.settings_described_video_description
        SettingsItem.Quality -> R.string.settings_quality_description
        else -> R.string.settings_autoplay_description
    }

@Composable
internal fun PlaybackSettingContent(
    item: SettingsItem,
    preferences: PlaybackPreferences,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Body(stringResource(item.description()))
        Text(
            item.valueLabel(preferences),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag(SettingsTestTags.value(item) + "_detail"),
        )
        Body(stringResource(R.string.settings_change_hint))
    }
}
