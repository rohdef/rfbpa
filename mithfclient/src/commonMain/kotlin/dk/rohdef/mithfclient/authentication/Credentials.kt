package dk.rohdef.mithfclient.authentication

import dk.rohdef.MithfSalarySystem
import dk.rohdef.helperplanning.SalarySystemRepository

data class Credentials(
    val username: String,
    val password: String,
) : SalarySystemRepository.Credentials<MithfSalarySystem> {
    override fun toString(): String = "Credentials(username=$username, password=***)"
}