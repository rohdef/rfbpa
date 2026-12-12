package dk.rohdef.mithfclient

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

@Serializable(with = MithfShiftIdSerializer::class)
@JvmInline
value class MithfShiftId(val value: String)

@Serializable(with = MithfHelperIdSerializer::class)
@JvmInline
value class MithfHelperId(val value: String)

private fun Decoder.decodeId(): String {
    if (this !is JsonDecoder) return decodeString()
    val primitive = decodeJsonElement() as? JsonPrimitive
        ?: throw SerializationException("Expected a string or integer ID")
    if (!primitive.isString && !primitive.content.matches(Regex("-?(0|[1-9][0-9]*)"))) {
        throw SerializationException("Expected a string or integer ID")
    }
    return primitive.content
}

object MithfShiftIdSerializer : KSerializer<MithfShiftId> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MithfShiftId", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder) = MithfShiftId(decoder.decodeId())
    override fun serialize(encoder: Encoder, value: MithfShiftId) = encoder.encodeString(value.value)
}

object MithfHelperIdSerializer : KSerializer<MithfHelperId> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MithfHelperId", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder) = MithfHelperId(decoder.decodeId())
    override fun serialize(encoder: Encoder, value: MithfHelperId) = encoder.encodeString(value.value)
}