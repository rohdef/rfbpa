package dk.rohdef.mithfclient.dto.request

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ShiftPlanTicketRequest(
    @SerialName("btok")
    val token: String,
) {
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    @SerialName("a")
    val action: String = "borger_billet"

    override fun toString() = "ShiftPlanTicketRequest(action=$action, token=***)"
}