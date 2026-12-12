package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.helperplanning.shifts.ShiftId

class InMemoryMithfShiftReferences : MithfShiftReferences {
    private val mappings = mutableMapOf<MithfShiftId, ShiftId>()

    override suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<MithfShiftReferences.ShiftIdNotFound, ShiftId> =
        mappings[mithfShiftId]?.right() ?: MithfShiftReferences.ShiftIdNotFound(mithfShiftId).left()

    override suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<MithfShiftReferences.MithfShiftIdNotFound, MithfShiftId> =
        mappings.entries.find { it.value == shiftId }?.key?.right()
            ?: MithfShiftReferences.MithfShiftIdNotFound(shiftId).left()

    override suspend fun saveShiftReference(mithfShiftId: MithfShiftId, shiftId: ShiftId): Either<Unit, Unit> {
        mappings[mithfShiftId] = shiftId
        return Unit.right()
    }
}