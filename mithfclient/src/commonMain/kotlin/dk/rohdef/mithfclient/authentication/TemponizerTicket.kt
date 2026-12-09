package dk.rohdef.mithfclient.authentication

data class TemponizerTicket(
    val ticket: String,
) {
    override fun toString(): String = "TemponizerTicket(ticket=***)"
}