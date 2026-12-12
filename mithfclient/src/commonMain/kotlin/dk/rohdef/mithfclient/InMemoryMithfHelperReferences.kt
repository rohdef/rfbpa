package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.helperplanning.helpers.HelperId

class InMemoryMithfHelperReferences : MithfHelperReferences {
    private val mappings = mutableListOf<HelperIdMapping>()

    override suspend fun helperById(id: HelperId): Either<MithfHelperReferences.FindIdMappingError.HelperIdNotFound, HelperIdMapping> =
        mappings.find { it.helperId == id }?.right()
            ?: MithfHelperReferences.FindIdMappingError.HelperIdNotFound(id).left()

    override suspend fun helperByNumber(number: String): Either<MithfHelperReferences.FindIdMappingError.HelperNumberNotFound, HelperIdMapping> =
        mappings.find { it.helperNumber == number }?.right()
            ?: MithfHelperReferences.FindIdMappingError.HelperNumberNotFound(number).left()

    override suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<MithfHelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping> =
        mappings.find { it.mithfHelperId == mithfHelperId }?.right()
            ?: MithfHelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId).left()

    override suspend fun saveHelperReference(mapping: HelperIdMapping): Either<Unit, HelperId> {
        val existing = mappings.find { it.helperId == mapping.helperId }

        if (existing == null) {
            mappings.add(mapping)
        } else if (existing.mithfHelperId == null && mapping.mithfHelperId != null) {
            mappings[mappings.indexOf(existing)] = mapping
        }

        return mapping.helperId.right()
    }
}