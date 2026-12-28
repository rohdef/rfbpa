package dk.rohdef.mithfclient.shift

import dk.rohdef.mithfclient.decodeId
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = MithfShiftId.MithfShiftIdSerializer::class)
@JvmInline
value class MithfShiftId(val value: String) {
    object MithfShiftIdSerializer : KSerializer<MithfShiftId> {
        override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MithfShiftId", PrimitiveKind.STRING)
        override fun deserialize(decoder: Decoder) = MithfShiftId(decoder.decodeId())
        override fun serialize(encoder: Encoder, value: MithfShiftId) = encoder.encodeString(value.value)
    }
}