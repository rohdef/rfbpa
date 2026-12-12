package dk.rohdef.mithfclient.dto.request

import dk.rohdef.mithfclient.shift.MithfShiftId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HelpersRequest(
    val csrf: String,
    @SerialName("eid")
    val mithfShiftId: MithfShiftId,
) {
    val a = "pulje"
}