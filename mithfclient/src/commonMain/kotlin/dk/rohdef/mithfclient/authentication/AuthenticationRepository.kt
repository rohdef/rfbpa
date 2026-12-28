package dk.rohdef.mithfclient.authentication

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import dk.rohdef.MithfSalarySystem
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository

interface AuthenticationRepository<CredentialsImplementation : SalarySystemRepository.Credentials<MithfSalarySystem>> {
    fun getCredentials(subject: RfbpaPrincipal.Subject): Either<Unit, CredentialsImplementation>
    fun setCredentials(subject: RfbpaPrincipal.Subject, credentials: CredentialsImplementation)

    fun getUserToken(subject: RfbpaPrincipal.Subject): Either<Unit, UserToken>
    fun setUserToken(subject: RfbpaPrincipal.Subject, token: UserToken)

    fun getShiftPlanToken(subject: RfbpaPrincipal.Subject): Either<Unit, ShiftPlanToken>
    fun setShiftPlanToken(subject: RfbpaPrincipal.Subject, token: ShiftPlanToken)

    fun getSession(subject: RfbpaPrincipal.Subject): Either<Unit, MithfSession>
    fun setSession(subject: RfbpaPrincipal.Subject, session: MithfSession)

    fun clearSession(subject: RfbpaPrincipal.Subject)

    class InMemory : AuthenticationRepository<Credentials> {
        private val credentials = mutableMapOf<RfbpaPrincipal.Subject, Credentials>()
        private val userTokens = mutableMapOf<RfbpaPrincipal.Subject, UserToken>()
        private val shiftPlanTokens = mutableMapOf<RfbpaPrincipal.Subject, ShiftPlanToken>()
        private val sessions = mutableMapOf<RfbpaPrincipal.Subject, MithfSession>()

        override fun getCredentials(subject: RfbpaPrincipal.Subject): Either<Unit, Credentials> = credentials[subject]?.right() ?: Unit.left()
        override fun setCredentials(subject: RfbpaPrincipal.Subject, credentials: Credentials) {
            this.credentials[subject] = credentials
        }

        override fun getUserToken(subject: RfbpaPrincipal.Subject): Either<Unit, UserToken> = userTokens[subject]?.right() ?: Unit.left()
        override fun setUserToken(subject: RfbpaPrincipal.Subject, token: UserToken) {
            userTokens[subject] = token
        }

        override fun getShiftPlanToken(subject: RfbpaPrincipal.Subject): Either<Unit, ShiftPlanToken> = shiftPlanTokens[subject]?.right() ?: Unit.left()
        override fun setShiftPlanToken(subject: RfbpaPrincipal.Subject, token: ShiftPlanToken) {
            shiftPlanTokens[subject] = token
        }

        override fun getSession(subject: RfbpaPrincipal.Subject): Either<Unit, MithfSession> = sessions[subject]?.right() ?: Unit.left()
        override fun setSession(subject: RfbpaPrincipal.Subject, session: MithfSession) {
            sessions[subject] = session
        }
        override fun clearSession(subject: RfbpaPrincipal.Subject) {
            sessions.remove(subject)
        }
    }
}