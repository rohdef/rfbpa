package dk.rohdef.helperplanning.salary_helper

import dk.rohdef.helperplanning.helpers.Helper
import dk.rohdef.helperplanning.helpers.HelperId

data class SalaryHelper(
    val helperId: HelperId,
    val name: String,
    val helperNumber: String,
    val mithfId: String,
    val email: String,
) {
    private val shortNameCheat = mapOf("foo" to "bar").withDefault { it }

    fun toHelper(): Helper = Helper(helperId, name, shortNameCheat.getValue(helperNumber))
}