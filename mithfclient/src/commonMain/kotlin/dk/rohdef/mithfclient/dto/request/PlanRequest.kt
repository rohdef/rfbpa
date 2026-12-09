package dk.rohdef.mithfclient.dto.request

import kotlinx.datetime.LocalDate
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlanRequest(
    @SerialName("tok")
    val token: String,

    @SerialName("fra")
    val from: LocalDate,

    @SerialName("til")
    val to: LocalDate,
) {
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    @SerialName("a")
    val action: String = "plan"

    override fun toString() = "PlanRequest(from=$from, to=$to, token=***)"
}
