package dk.rohdef.mithfclient.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OptionsResponse(
    @SerialName("muligheder")
    val options: Options,
) : OptionsResult {
    @Serializable
    data class Options(
        @SerialName("kunder")
        val customers: List<Customer>,
        @SerialName("valgtKunde")
        val selectedCustomer: String,
        @SerialName("valgtBevilling")
        val selectedGrant: String,
        @SerialName("bevillinger")
        val grants: List<Grant>,
    )

    @Serializable
    data class Customer(
        val id: String,
        @SerialName("navn")
        val name: String,
    )

    @Serializable
    data class Grant(
        val id: String,
        @SerialName("navn")
        val name: String,
    )
}