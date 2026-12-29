package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

@Serializable(with = HelpersResultSerializer::class)
sealed interface HelpersResult

object HelpersResultSerializer : JsonContentPolymorphicSerializer<HelpersResult>(HelpersResult::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<HelpersResult> {
        val ok = element.jsonObject["ok"] as? JsonPrimitive
        return when (ok?.booleanOrNull) {
            true -> HelpersResponse.serializer()
            false -> ErrorResponse.serializer()
            null -> throw SerializationException("Helpers response must contain a boolean ok field")
        }
    }
}