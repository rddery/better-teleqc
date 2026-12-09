package ca.betterteleqc.tv.core.data.catalog

import ca.betterteleqc.tv.core.model.DataError

/** A screen's worth of data assembled from one or more feeds. */
internal data class Loaded<T>(
    val value: T,
    /** At least one part came from a copy past its TTL. */
    val isStale: Boolean,
    /** First failure among the parts (a stale copy or a missing optional part stood in for it). */
    val error: DataError? = null,
)

internal fun <T> Fetched<T>.toLoaded(): Loaded<T> = Loaded(value, isStale, refreshError)
