package ca.betterteleqc.tv.core.player

import android.media.MediaDrm
import androidx.media3.common.C
import javax.inject.Inject

/** What the device can decrypt; lets [SourceSelector] skip DRM sources a device cannot play. */
interface DrmCapabilities {
    val widevineSupported: Boolean
}

class MediaDrmCapabilities
    @Inject
    constructor() : DrmCapabilities {
        override val widevineSupported: Boolean by lazy { MediaDrm.isCryptoSchemeSupported(C.WIDEVINE_UUID) }
    }
