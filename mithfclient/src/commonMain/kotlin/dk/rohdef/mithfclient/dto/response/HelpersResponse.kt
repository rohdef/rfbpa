package dk.rohdef.mithfclient.dto.response

import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HelpersResponse(
    @SerialName("grupper")
    val groups: List<HelperGroupsResponse>,
) : HelpersResult {
    val helpersByGroup: Map<String, List<HelperResponse>>
        get() = groups.associate { it.name to it.helpers }

    @Serializable
    data class HelperGroupsResponse(
        @SerialName("navn")
        val name: String,
        @SerialName("hjaelpere")
        val helpers: List<HelperResponse>,
    )

    @Serializable
    data class HelperResponse(
        @SerialName("navn")
        val name: String,
        @SerialName("nr")
        val helperNumber: MithfHelperNumber,
        @SerialName("vid")
        val mithfHelperId: MithfHelperId,
        @SerialName("mobil")
        val phoneNumber: String,
        @SerialName("mail")
        val email: String,
    )
}