package dk.rohdef.mithfclient

import arrow.core.Either
import dk.rohdef.helperplanning.helpers.HelperId

data class HelperIdMapping(
    val helperId: HelperId,
    val helperNumber: String,
    val mithfHelperId: MithfHelperId?,
)

interface MithfHelperReferences {
    suspend fun helperById(id: HelperId): Either<FindIdMappingError.HelperIdNotFound, HelperIdMapping>
    suspend fun helperByNumber(number: String): Either<FindIdMappingError.HelperNumberNotFound, HelperIdMapping>
    suspend fun helperByMithfHelperId(mithfHelperId: MithfHelperId): Either<FindIdMappingError.HelperMithfHelperIdNotFound, HelperIdMapping>
    suspend fun saveHelperReference(mapping: HelperIdMapping): Either<Unit, HelperId>

    sealed interface FindIdMappingError {
        data class HelperIdNotFound(val id: HelperId) : FindIdMappingError
        data class HelperNumberNotFound(val number: String) : FindIdMappingError
        data class HelperMithfHelperIdNotFound(val mithfHelperId: MithfHelperId) : FindIdMappingError
    }
}