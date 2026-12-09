package ca.betterteleqc.tv.core.network.applicaster

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder

/**
 * List serializer that drops elements it cannot decode instead of failing the whole document: a CMS editor
 * mistake in one card must not blank a rail. JSON only.
 */
class SkippingListSerializer<E>(
    private val element: KSerializer<E>,
) : KSerializer<List<E>> {
    private val delegate = ListSerializer(element)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<E> {
        val json = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val array = json.decodeJsonElement() as? JsonArray
        return array.orEmpty().mapNotNull { item ->
            // SerializationException is an IllegalArgumentException; both mean "this entry is not usable".
            try {
                json.json.decodeFromJsonElement(element, item)
            } catch (ignored: IllegalArgumentException) {
                null
            }
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: List<E>,
    ) = delegate.serialize(encoder, value)
}
