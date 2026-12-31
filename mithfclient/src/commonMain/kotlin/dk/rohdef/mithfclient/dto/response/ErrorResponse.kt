package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    @SerialName("fejl")
    val message: String,
) : PlanResult, HelpersResult, CreateShiftResult, BookShiftResult, OptionsResult
