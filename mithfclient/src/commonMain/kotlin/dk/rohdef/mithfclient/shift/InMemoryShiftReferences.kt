package dk.rohdef.mithfclient.shift

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.helperplanning.shifts.ShiftId

class InMemoryShiftReferences : ShiftReferences {
    private val mappings = mutableMapOf<MithfShiftId, ShiftId>()

    override suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<ShiftReferences.ShiftIdNotFound, ShiftId> =
        mappings[mithfShiftId]?.right() ?: ShiftReferences.ShiftIdNotFound(mithfShiftId).left()

    override suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<ShiftReferences.MithfShiftIdNotFound, MithfShiftId> =
        mappings.entries.find { it.value == shiftId }?.key?.right()
            ?: ShiftReferences.MithfShiftIdNotFound(shiftId).left()

    override suspend fun saveShiftReference(mithfShiftId: MithfShiftId, shiftId: ShiftId): Either<Unit, Unit> {
        mappings[mithfShiftId] = shiftId
        return Unit.right()
    }
}