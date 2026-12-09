package ca.betterteleqc.tv.feature.live

import ca.betterteleqc.tv.core.model.LiveChannel

object LiveTestTags {
    fun card(channel: LiveChannel) = "live_card_${channel.scheduleSlug}"

    fun show(channel: LiveChannel) = "live_show_${channel.scheduleSlug}"

    fun loading(channel: LiveChannel) = "live_loading_${channel.scheduleSlug}"
}
