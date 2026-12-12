package dk.rohdef.mithfclient.helper

import arrow.core.Either
import dk.rohdef.helperplanning.helpers.HelperId

interface HelperReferences {
    suspend fun helperById(id: HelperId): Either<FindIdMappingError.HelperIdNotFound, HelperIdMapping>
    suspend fun helperByNumber(number: MithfHelperNumber): Either<FindIdMappingError.HelperNumberNotFound, HelperIdMapping>
    suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping>
    suspend fun saveHelperReference(mapping: HelperIdMapping): Either<Unit, HelperId>

    sealed interface FindIdMappingError {
        data class HelperIdNotFound(val id: HelperId) : FindIdMappingError
        data class HelperNumberNotFound(val number: MithfHelperNumber) : FindIdMappingError
        data class HelperMithfHelperIdNotFound(val mithfHelperId: MithfHelperId) : FindIdMappingError
    }
}