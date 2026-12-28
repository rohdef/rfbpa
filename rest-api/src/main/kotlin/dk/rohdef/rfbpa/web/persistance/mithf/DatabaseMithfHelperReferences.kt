package dk.rohdef.rfbpa.web.persistance.mithf

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.ensure
import arrow.core.right
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import dk.rohdef.rfbpa.web.DatabaseConnection
import dk.rohdef.rfbpa.web.DatabaseConnection.databaseQuery
import dk.rohdef.rfbpa.web.DatabaseConnection.dbQuery
import io.github.oshai.kotlinlogging.KotlinLogging
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

class DatabaseMithfHelperReferences : HelperReferences {
    private val log = KotlinLogging.logger {}

    private fun mapping(row: ResultRow) = HelperIdMapping(
        HelperId(row[MithfHelperReferenceTable.helperId]),
        MithfHelperNumber(row[MithfHelperReferenceTable.helperNumber]),
        MithfHelperId(row[MithfHelperReferenceTable.mithfHelperId]),
    )

    override suspend fun helperById(id: HelperId): Either<HelperReferences.FindIdMappingError.HelperIdNotFound, HelperIdMapping> =
        dbQuery {
            MithfHelperReferenceTable.selectAll()
                .where { MithfHelperReferenceTable.helperId eq id.value }
                .singleOrNull()?.let { mapping(it).right() }
                ?: HelperReferences.FindIdMappingError.HelperIdNotFound(id).left()
        }

    override suspend fun helperByNumber(number: MithfHelperNumber): Either<HelperReferences.FindIdMappingError.HelperNumberNotFound, HelperIdMapping> =
        dbQuery {
            MithfHelperReferenceTable.selectAll()
                .where { MithfHelperReferenceTable.helperNumber eq number.value }
                .singleOrNull()?.let { mapping(it).right() }
                ?: HelperReferences.FindIdMappingError.HelperNumberNotFound(number).left()
        }

    override suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping> =
        dbQuery {
            MithfHelperReferenceTable.selectAll()
                .where { MithfHelperReferenceTable.mithfHelperId eq mithfHelperId.value }
                .singleOrNull()?.let { mapping(it).right() }
                ?: HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId).left()
        }

    override suspend fun saveHelperReference(
        mapping: HelperIdMapping,
    ): Either<HelperReferences.SaveHelperReferenceError, HelperId> = databaseQuery({
        when (it) {
            DatabaseConnection.SqlError.Conflict -> HelperReferences.SaveHelperReferenceError.Conflict(mapping)
        }
    }) {
        val existing = MithfHelperReferenceTable.selectAll()
            .where {
                (MithfHelperReferenceTable.helperId eq mapping.helperId.value) or
                        (MithfHelperReferenceTable.helperNumber eq mapping.helperNumber.value) or
                        (MithfHelperReferenceTable.mithfHelperId eq mapping.mithfHelperId.value)
            }
            .map { mapping(it) }

        when (existing.size) {
            0 -> {
                MithfHelperReferenceTable.insert {
                    it[helperId] = mapping.helperId.value
                    it[helperNumber] = mapping.helperNumber.value
                    it[mithfHelperId] = mapping.mithfHelperId.value
                }
                mapping.helperId
            }

            1 -> existing.single()
                .also {
                    ensure(it == mapping) { HelperReferences.SaveHelperReferenceError.Conflict(mapping) }
                }.helperId

            else -> raise(HelperReferences.SaveHelperReferenceError.Conflict(mapping))
        }
    }
}