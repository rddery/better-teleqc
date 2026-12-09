package ca.betterteleqc.tv.core.model

/** Why content could not be loaded, independent of the HTTP/parsing library underneath. */
sealed interface DataError {
    /** No connection, DNS, TLS or timeout. */
    data object Network : DataError

    data object NotFound : DataError

    data class Server(
        val httpCode: Int,
    ) : DataError

    /** The response was not the JSON we expect (or not JSON at all). */
    data object Parse : DataError
}

/** State of a screen's data: cached content stays on screen while it refreshes or if the refresh fails. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data class Ready<T>(
        val value: T,
        val isRefreshing: Boolean = false,
        val refreshError: DataError? = null,
    ) : LoadState<T>

    data class Failed(
        val error: DataError,
    ) : LoadState<Nothing>
}
