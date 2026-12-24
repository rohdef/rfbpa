package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

@Serializable(with = BookShiftResultSerializer::class)
sealed interface BookShiftResult

object BookShiftResultSerializer : JsonContentPolymorphicSerializer<BookShiftResult>(BookShiftResult::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<BookShiftResult> {
        val ok = element.jsonObject["ok"] as? JsonPrimitive
        return when (ok?.booleanOrNull) {
            true -> BookShiftResponse.serializer()
            false -> ErrorResponse.serializer()
            null -> throw SerializationException("Book shift response must contain a boolean ok field")
        }
    }
}