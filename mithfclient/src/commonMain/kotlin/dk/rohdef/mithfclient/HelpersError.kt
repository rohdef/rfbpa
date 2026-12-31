package dk.rohdef.mithfclient

sealed interface HelpersError {
    data object NotAuthenticated : HelpersError
    data class Unknown(val message: String) : HelpersError
}