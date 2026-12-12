package dk.rohdef.mithfclient

import arrow.core.Either
import dk.rohdef.helperplanning.shifts.ShiftId

interface MithfShiftReferences {
    suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<ShiftIdNotFound, ShiftId>
    suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<MithfShiftIdNotFound, MithfShiftId>
    suspend fun saveShiftReference(mithfShiftId: MithfShiftId, shiftId: ShiftId): Either<Unit, Unit>

    data class ShiftIdNotFound(val mithfShiftId: MithfShiftId)
    data class MithfShiftIdNotFound(val shiftId: ShiftId)
}