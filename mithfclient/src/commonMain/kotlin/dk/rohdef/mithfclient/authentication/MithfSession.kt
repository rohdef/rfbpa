package dk.rohdef.mithfclient.authentication

@JvmInline
value class MithfSession(
    val value: String,
) {
    override fun toString() = "MithfSession(value=***)"
}