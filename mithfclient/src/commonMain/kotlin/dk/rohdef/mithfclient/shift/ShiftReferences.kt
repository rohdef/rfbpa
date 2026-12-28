package dk.rohdef.mithfclient.shift

import arrow.core.Either
import dk.rohdef.helperplanning.shifts.ShiftId

interface ShiftReferences {
    suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<ShiftIdNotFound, ShiftId>
    suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<MithfShiftIdNotFound, MithfShiftId>
    suspend fun saveShiftReference(mithfShiftId: MithfShiftId, shiftId: ShiftId): Either<SaveShiftReferenceError, Unit>

    sealed interface SaveShiftReferenceError {
        data class Conflict(val mithfShiftId: MithfShiftId, val shiftId: ShiftId) : SaveShiftReferenceError
    }

    data class ShiftIdNotFound(val mithfShiftId: MithfShiftId)
    data class MithfShiftIdNotFound(val shiftId: ShiftId)
}