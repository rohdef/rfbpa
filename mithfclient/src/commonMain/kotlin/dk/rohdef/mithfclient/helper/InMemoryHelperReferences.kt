package dk.rohdef.mithfclient.helper

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.helperplanning.helpers.HelperId

class InMemoryHelperReferences : HelperReferences {
    private val mappings = mutableListOf<HelperIdMapping>()

    override suspend fun helperById(id: HelperId): Either<HelperReferences.FindIdMappingError.HelperIdNotFound, HelperIdMapping> =
        mappings.find { it.helperId == id }?.right()
            ?: HelperReferences.FindIdMappingError.HelperIdNotFound(id).left()

    override suspend fun helperByNumber(number: MithfHelperNumber): Either<HelperReferences.FindIdMappingError.HelperNumberNotFound, HelperIdMapping> =
        mappings.find { it.helperNumber == number }?.right()
            ?: HelperReferences.FindIdMappingError.HelperNumberNotFound(number).left()

    override suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping> =
        mappings.find { it.mithfHelperId == mithfHelperId }?.right()
            ?: HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId).left()

    override suspend fun saveHelperReference(mapping: HelperIdMapping): Either<Unit, HelperId> {
        val existing = mappings.find { it.helperId == mapping.helperId }

        if (existing == null) {
            mappings.add(mapping)
        } else {
            mappings[mappings.indexOf(existing)] = mapping
        }

        return mapping.helperId.right()
    }
}