package dk.rohdef.mithfclient

import kotlinx.serialization.SerializationException
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// TODO deal better with decoding
fun Decoder.decodeId(): String {
    if (this !is JsonDecoder) return decodeString()
    val primitive = decodeJsonElement() as? JsonPrimitive
        ?: throw SerializationException("Expected a string or integer ID")
    return primitive.contentOrNull ?: throw SerializationException("Null not expected")
}