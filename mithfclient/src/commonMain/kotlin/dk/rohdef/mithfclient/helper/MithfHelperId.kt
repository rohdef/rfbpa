package dk.rohdef.mithfclient.helper

import dk.rohdef.mithfclient.decodeId
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = MithfHelperId.MithfHelperIdSerializer::class)
@JvmInline
value class MithfHelperId(val value: String) {
    object MithfHelperIdSerializer : KSerializer<MithfHelperId> {
        override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MithfHelperId", PrimitiveKind.STRING)
        override fun deserialize(decoder: Decoder) = MithfHelperId(decoder.decodeId())
        override fun serialize(encoder: Encoder, value: MithfHelperId) = encoder.encodeString(value.value)
    }
}