package dk.rohdef.mithfclient.helper

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import dk.rohdef.helperplanning.helpers.HelperId

class InMemoryHelperReferences : HelperReferences {
    private val mappings = mutableListOf<HelperIdMapping>()

    override suspend fun helperById(
        id: HelperId,
    ): Either<HelperReferences.FindIdMappingError.HelperIdNotFound, HelperIdMapping> = either {
        ensureNotNull(mappings.find { it.helperId == id }) {
            HelperReferences.FindIdMappingError.HelperIdNotFound(id)
        }
    }

    override suspend fun helperByNumber(
        number: MithfHelperNumber,
    ): Either<HelperReferences.FindIdMappingError.HelperNumberNotFound, HelperIdMapping> = either {
        ensureNotNull(mappings.find { it.helperNumber == number }) {
            HelperReferences.FindIdMappingError.HelperNumberNotFound(number)
        }
    }

    override suspend fun helperByMithfHelperId(
        mithfHelperId: MithfHelperId,
    ): Either<HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping> = either {
        ensureNotNull(mappings.find { it.mithfHelperId == mithfHelperId }) {
            HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId)
        }
    }

    override suspend fun saveHelperReference(
        mapping: HelperIdMapping,
    ): Either<HelperReferences.SaveHelperReferenceError, HelperId> = either {
        ensure(mappings.none {
            it != mapping &&
                    (it.helperId == mapping.helperId || it.helperNumber == mapping.helperNumber || it.mithfHelperId == mapping.mithfHelperId)
        }) {
            HelperReferences.SaveHelperReferenceError.Conflict(mapping)
        }
        if (mapping !in mappings) {
            mappings.add(mapping)
        }

        mapping.helperId
    }
}