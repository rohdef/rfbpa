package dk.rohdef.mithfclient.helper

import dk.rohdef.mithfclient.decodeId
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = MithfHelperNumber.MithfHelperNumberSerializer::class)
@JvmInline
value class MithfHelperNumber(val value: String) {
    object MithfHelperNumberSerializer : KSerializer<MithfHelperNumber> {
        override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MithfHelperNumber", PrimitiveKind.STRING)
        override fun deserialize(decoder: Decoder) = MithfHelperNumber(decoder.decodeId())
        override fun serialize(encoder: Encoder, value: MithfHelperNumber) = encoder.encodeString(value.value)
    }
}