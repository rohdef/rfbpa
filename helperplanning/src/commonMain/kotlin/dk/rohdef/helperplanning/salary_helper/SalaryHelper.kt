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
    fun toHelper(): Helper = Helper(HelperId(helperId), name, name)
}