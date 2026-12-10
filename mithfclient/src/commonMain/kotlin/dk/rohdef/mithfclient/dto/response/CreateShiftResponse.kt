package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.Serializable

@Serializable
data class CreateShiftResponse(
    val eid: String,
    val eids: List<String>,
) : CreateShiftResult
