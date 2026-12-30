package dk.rohdef.mithfclient.authentication

@JvmInline
value class UserToken(
    val token: String,
) {
    override fun toString() = "UserToken(token=***)"
}
