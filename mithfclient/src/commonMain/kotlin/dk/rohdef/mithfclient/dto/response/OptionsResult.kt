package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

@Serializable(with = OptionsResultSerializer::class)
sealed interface OptionsResult

object OptionsResultSerializer : JsonContentPolymorphicSerializer<OptionsResult>(OptionsResult::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<OptionsResult> {
        val ok = element.jsonObject["ok"] as? JsonPrimitive
        return when (ok?.booleanOrNull) {
            true -> OptionsResponse.serializer()
            false -> ErrorResponse.serializer()
            null -> throw SerializationException("Options response must contain a boolean ok field")
        }
    }
}