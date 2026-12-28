package dk.rohdef.mithfclient.authentication

@JvmInline
value class MithfShiftPlanTicket(
    val value: String,
) {
    override fun toString(): String = "MithfShiftPlanTicket(ticket=***)"
}