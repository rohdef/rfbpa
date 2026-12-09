package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.SerialName

data class ErrorResponse(
    @SerialName("fejl")
    val message: String,
)
