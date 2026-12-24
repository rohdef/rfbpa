package dk.rohdef.mithfclient

import dk.rohdef.rfweeks.YearWeekDayAtTime

sealed interface CreateShiftError {
    data class InvalidToken(
        val start: YearWeekDayAtTime,
        val end: YearWeekDayAtTime,
    ) : CreateShiftError

    data class Unknown(val message: String) : CreateShiftError
}