package dk.rohdef.mithfclient.authentication

@JvmInline
value class MithfSsoTicket(
    val value: String,
) {
    override fun toString(): String = "TemponizerTicket(ticket=***)"
}