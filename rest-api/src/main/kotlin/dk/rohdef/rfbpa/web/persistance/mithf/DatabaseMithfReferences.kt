package dk.rohdef.rfbpa.web.persistance.mithf

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.mithfclient.HelperIdMapping
import dk.rohdef.mithfclient.MithfHelperId
import dk.rohdef.mithfclient.MithfHelperReferences
import dk.rohdef.mithfclient.MithfShiftId
import dk.rohdef.mithfclient.MithfShiftReferences
import dk.rohdef.rfbpa.web.DatabaseConnection.dbQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import java.sql.SQLException

class DatabaseMithfHelperReferences : MithfHelperReferences {
    private fun mapping(row: ResultRow) = HelperIdMapping(
        HelperId(row[MithfHelperReferenceTable.helperId]),
        row[MithfHelperReferenceTable.helperNumber],
        row[MithfHelperReferenceTable.mithfHelperId]?.let(::MithfHelperId),
    )

    override suspend fun helperById(id: HelperId): Either<MithfHelperReferences.FindIdMappingError.HelperIdNotFound, HelperIdMapping> = dbQuery {
        MithfHelperReferenceTable.selectAll()
            .where { MithfHelperReferenceTable.helperId eq id.value }
            .singleOrNull()?.let { mapping(it).right() }
            ?: MithfHelperReferences.FindIdMappingError.HelperIdNotFound(id).left()
    }

    override suspend fun helperByNumber(number: String): Either<MithfHelperReferences.FindIdMappingError.HelperNumberNotFound, HelperIdMapping> = dbQuery {
        MithfHelperReferenceTable.selectAll()
            .where { MithfHelperReferenceTable.helperNumber eq number }
            .singleOrNull()?.let { mapping(it).right() }
            ?: MithfHelperReferences.FindIdMappingError.HelperNumberNotFound(number).left()
    }

    override suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<MithfHelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping> = dbQuery {
        MithfHelperReferenceTable.selectAll()
            .where { MithfHelperReferenceTable.mithfHelperId eq mithfHelperId.value }
            .singleOrNull()?.let { mapping(it).right() }
            ?: MithfHelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId).left()
    }

    override suspend fun saveHelperReference(mapping: HelperIdMapping): Either<Unit, HelperId> = dbQuery {
            MithfHelperReferenceTable.upsert(
                MithfHelperReferenceTable.helperNumber,
                onUpdate = {
                    it[MithfHelperReferenceTable.helperNumber] = mapping.helperNumber
                }
            ) {
                it[helperId] = mapping.helperId.value
                it[helperNumber] = mapping.helperNumber
                it[mithfHelperId] = mapping.mithfHelperId?.value
            }
        mapping.helperId.right()
    }
}

class DatabaseMithfShiftReferences : MithfShiftReferences {
    override suspend fun mithfShiftIdToShiftId(mithfShiftId: MithfShiftId): Either<MithfShiftReferences.ShiftIdNotFound, ShiftId> = dbQuery {
        MithfShiftReferenceTable.selectAll().where { MithfShiftReferenceTable.mithfShiftId eq mithfShiftId.value }
            .singleOrNull()?.let { ShiftId(it[MithfShiftReferenceTable.shiftId]).right() }
            ?: MithfShiftReferences.ShiftIdNotFound(mithfShiftId).left()
    }

    override suspend fun shiftIdToMithfShiftId(shiftId: ShiftId): Either<MithfShiftReferences.MithfShiftIdNotFound, MithfShiftId> = dbQuery {
        MithfShiftReferenceTable.selectAll().where { MithfShiftReferenceTable.shiftId eq shiftId.id }
            .singleOrNull()?.let { MithfShiftId(it[MithfShiftReferenceTable.mithfShiftId]).right() }
            ?: MithfShiftReferences.MithfShiftIdNotFound(shiftId).left()
    }

    override suspend fun saveShiftReference(mithfShiftId: MithfShiftId, shiftId: ShiftId): Either<Unit, Unit> = try {
        dbQuery {
            val existing = MithfShiftReferenceTable.selectAll()
                .where { MithfShiftReferenceTable.shiftId eq shiftId.id }.singleOrNull()
            if (existing != null) {
                if (existing[MithfShiftReferenceTable.mithfShiftId] == mithfShiftId.value) Unit.right() else Unit.left()
            } else {
                MithfShiftReferenceTable.insert {
                    it[MithfShiftReferenceTable.mithfShiftId] = mithfShiftId.value
                    it[MithfShiftReferenceTable.shiftId] = shiftId.id
                }
                Unit.right()
            }
        }
    } catch (exception: SQLException) {
        if (exception.sqlState?.startsWith("23") == true) Unit.left() else throw exception
    }
}