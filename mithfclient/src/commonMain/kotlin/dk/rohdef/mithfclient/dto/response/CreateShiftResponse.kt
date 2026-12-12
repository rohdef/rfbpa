package dk.rohdef.mithfclient.dto.response

import dk.rohdef.mithfclient.shift.MithfShiftId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateShiftResponse(
    @SerialName("eid")
    val mithfShiftId: MithfShiftId,
    @SerialName("eids")
    val mithfShiftIds: List<MithfShiftId>,
) : CreateShiftResult
