package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ShiftPlanTicketResponse(
    val ok: Boolean,
    @SerialName("billet")
    val ticket: String,
)