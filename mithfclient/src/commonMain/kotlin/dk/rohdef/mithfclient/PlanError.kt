package dk.rohdef.mithfclient

sealed interface PlanError {
    data object NotAuthenticated : PlanError
    data class Unknown(val message: String) : PlanError
}