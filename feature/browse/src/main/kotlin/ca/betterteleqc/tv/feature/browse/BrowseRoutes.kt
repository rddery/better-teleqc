package ca.betterteleqc.tv.feature.browse

import kotlinx.serialization.Serializable

/** "Parcourir": rails of sections and collections. */
@Serializable
data object BrowseRoute

/** A section page (Films, Documentaires…); also the top-level "Jeunesse" tab with slug `jeunesse`. */
@Serializable
data class ShowcaseRoute(
    val slug: String,
)

/** Grid of a curated collection. */
@Serializable
data class ProductSetRoute(
    val slug: String,
)
