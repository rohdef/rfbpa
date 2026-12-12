package dk.rohdef.mithfclient.dto.response

import dk.rohdef.mithfclient.shift.MithfShiftId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BookShiftResponse(
    @SerialName("eid")
    val mithfShiftId: MithfShiftId,
) : BookShiftResult