package ca.betterteleqc.tv.feature.browse

import ca.betterteleqc.tv.core.model.Tile

object ProductSetTestTags {
    const val GRID = "productset_grid"
    const val TITLE = "productset_title"
    const val LOADING_MORE = "productset_loading_more"
    const val LOAD_MORE_ERROR = "productset_load_more_error"
    const val RETRY_MORE = "productset_retry_more"

    fun card(
        index: Int,
        tile: Tile,
    ) = "productset/$index/${tile.id}"
}
