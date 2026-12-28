package dk.rohdef.mithfclient.shift

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import dk.rohdef.helperplanning.shifts.ShiftId

class InMemoryShiftReferences : ShiftReferences {
    private val mappings = mutableMapOf<MithfShiftId, ShiftId>()

    override suspend fun mithfShiftIdToShiftId(
        mithfShiftId: MithfShiftId,
    ): Either<ShiftReferences.ShiftIdNotFound, ShiftId> = either {
        ensureNotNull(mappings[mithfShiftId]) {
            ShiftReferences.ShiftIdNotFound(mithfShiftId)
        }
    }

    override suspend fun shiftIdToMithfShiftId(
        shiftId: ShiftId,
    ): Either<ShiftReferences.MithfShiftIdNotFound, MithfShiftId> = either {
        ensureNotNull(mappings.entries.find { it.value == shiftId }?.key) {
            ShiftReferences.MithfShiftIdNotFound(shiftId)
        }
    }

    override suspend fun saveShiftReference(
        mithfShiftId: MithfShiftId,
        shiftId: ShiftId,
    ): Either<ShiftReferences.SaveShiftReferenceError, Unit> = either {
        ensure(mappings.none { (existingMithfId, existingId) ->
            (existingMithfId == mithfShiftId || existingId == shiftId) &&
                    (existingMithfId != mithfShiftId || existingId != shiftId)
        }) {
            ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, shiftId)
        }
        mappings[mithfShiftId] = shiftId
    }
}