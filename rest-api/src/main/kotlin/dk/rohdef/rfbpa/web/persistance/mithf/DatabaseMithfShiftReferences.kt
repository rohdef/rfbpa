package dk.rohdef.rfbpa.web.persistance.mithf

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.ensure
import arrow.core.right
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.rfbpa.web.DatabaseConnection
import dk.rohdef.rfbpa.web.DatabaseConnection.databaseQuery
import dk.rohdef.rfbpa.web.DatabaseConnection.dbQuery
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

class DatabaseMithfShiftReferences : ShiftReferences {
    override suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<ShiftReferences.ShiftIdNotFound, ShiftId> =
        dbQuery {
            MithfShiftReferenceTable.selectAll().where { MithfShiftReferenceTable.mithfShiftId eq mithfShiftId.value }
                .singleOrNull()?.let { ShiftId(it[MithfShiftReferenceTable.shiftId]).right() }
                ?: ShiftReferences.ShiftIdNotFound(mithfShiftId).left()
        }

    override suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<ShiftReferences.MithfShiftIdNotFound, MithfShiftId> =
        dbQuery {
            MithfShiftReferenceTable.selectAll().where { MithfShiftReferenceTable.shiftId eq shiftId.id }
                .singleOrNull()?.let { MithfShiftId(it[MithfShiftReferenceTable.mithfShiftId]).right() }
                ?: ShiftReferences.MithfShiftIdNotFound(shiftId).left()
        }

    override suspend fun saveShiftReference(
        mithfShiftId: MithfShiftId,
        shiftId: ShiftId,
    ): Either<ShiftReferences.SaveShiftReferenceError, Unit> = databaseQuery({
        when (it) {
            DatabaseConnection.SqlError.Conflict -> ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, shiftId)
        }
    }) {
        val existing = MithfShiftReferenceTable.selectAll()
            .where {
                (MithfShiftReferenceTable.shiftId eq shiftId.id) or
                    (MithfShiftReferenceTable.mithfShiftId eq mithfShiftId.value)
            }
            .toList()

        when (existing.size) {
            0 -> {
                MithfShiftReferenceTable.insert {
                    it[MithfShiftReferenceTable.mithfShiftId] = mithfShiftId.value
                    it[MithfShiftReferenceTable.shiftId] = shiftId.id
                }
            }

            1 -> {
                val row = existing.single()
                ensure(
                    row[MithfShiftReferenceTable.shiftId] == shiftId.id &&
                        row[MithfShiftReferenceTable.mithfShiftId] == mithfShiftId.value
                ) { ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, shiftId) }
            }

            else -> raise(ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, shiftId))
        }
    }
}