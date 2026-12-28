package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

@Serializable(with = PlanResultSerializer::class)
sealed interface PlanResult

object PlanResultSerializer : JsonContentPolymorphicSerializer<PlanResult>(PlanResult::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<PlanResult> {
        val ok = element.jsonObject["ok"] as? JsonPrimitive
        return when (ok?.booleanOrNull) {
            true -> PlanResponse.serializer()
            false -> ErrorResponse.serializer()
            null -> throw SerializationException("Plan response must contain a boolean ok field")
        }
    }
}