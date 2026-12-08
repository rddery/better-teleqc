package ca.betterteleqc.tv.core.player

import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes

/** Turns a resolved [PlaybackSource] into a Media3 [MediaItem] (DRM, sidecar captions, metadata). */
fun PlaybackSource.toMediaItem(): MediaItem {
    val builder =
        MediaItem
            .Builder()
            .setMediaId(videoId)
            .setUri(uri)
            .setMimeType(
                when (format) {
                    StreamFormat.DASH -> MimeTypes.APPLICATION_MPD
                    StreamFormat.HLS -> MimeTypes.APPLICATION_M3U8
                    StreamFormat.PROGRESSIVE -> MimeTypes.VIDEO_MP4
                },
            ).setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .setSubtitleConfigurations(
                textTracks.map { track ->
                    MediaItem.SubtitleConfiguration
                        .Builder(track.uri.toUri())
                        .setMimeType(MimeTypes.TEXT_VTT)
                        .setLanguage(track.language)
                        .setLabel(track.label)
                        .setRoleFlags(if (track.isCaptions) C.ROLE_FLAG_CAPTION else C.ROLE_FLAG_SUBTITLE)
                        .setSelectionFlags(if (track.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                        .build()
                },
            )
    widevineLicenseUrl?.let { license ->
        builder.setDrmConfiguration(
            MediaItem.DrmConfiguration
                .Builder(C.WIDEVINE_UUID)
                .setLicenseUri(license)
                .build(),
        )
    }
    return builder.build()
}
