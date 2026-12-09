package ca.betterteleqc.tv.core.network.applicaster

import ca.betterteleqc.tv.core.model.DataError
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** Decodes feed bodies; any malformed document becomes [ApplicasterException] with [DataError.Parse]. */
class ApplicasterParser
    @Inject
    constructor(
        private val json: Json,
    ) {
        fun page(body: String): FeedDto<BlockRefDto> = decode(FeedDto.serializer(BlockRefDto.serializer()), body)

        fun feed(body: String): FeedDto<EntryDto> = decode(FeedDto.serializer(EntryDto.serializer()), body)

        fun information(body: String): FeedDto<InformationEntryDto> =
            decode(FeedDto.serializer(InformationEntryDto.serializer()), body)

        private fun <T> decode(
            strategy: DeserializationStrategy<T>,
            body: String,
        ): T =
            try {
                json.decodeFromString(strategy, body)
            } catch (e: IllegalArgumentException) {
                // SerializationException (malformed JSON, wrong root type) is an IllegalArgumentException.
                throw ApplicasterException(DataError.Parse, e)
            }
    }
