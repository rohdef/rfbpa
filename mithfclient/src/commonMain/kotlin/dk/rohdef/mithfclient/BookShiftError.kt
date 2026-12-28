package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeekDayAtTime

sealed interface BookShiftError {
    data class InvalidToken(
        val mithfShiftId: MithfShiftId,
        val mithfHelperId: MithfHelperId,
    ) : BookShiftError

    data class Unknown(val message: String) : BookShiftError
}