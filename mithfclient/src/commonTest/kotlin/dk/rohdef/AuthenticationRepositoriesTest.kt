package dk.rohdef

import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.helper.InMemoryHelperReferences
import dk.rohdef.mithfclient.shift.InMemoryShiftReferences
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.HttpClient

class AuthenticationRepositoriesTest : FunSpec({
    test("credentials are stored independently for each subject") {
        val repository = AuthenticationRepository.InMemory()
        val first = RfbpaPrincipal.Subject("first")
        val second = RfbpaPrincipal.Subject("second")
        val credentials = Credentials("first", "password")

        repository.getCredentials(first) shouldBeLeft Unit
        repository.setCredentials(first, credentials)
        repository.getCredentials(first) shouldBeRight credentials

        repository.getCredentials(second) shouldBeLeft Unit
        repository.setCredentials(second, Credentials("second", "password"))
        repository.getCredentials(second) shouldBeRight Credentials("second", "password")

        repository.getCredentials(first) shouldBeRight credentials
    }

    test("user tokens are stored independently for each subject") {
        val repository = AuthenticationRepository.InMemory()
        val first = RfbpaPrincipal.Subject("first")
        val second = RfbpaPrincipal.Subject("second")

        repository.getUserToken(first) shouldBeLeft Unit
        repository.setUserToken(first, UserToken("user-1"))
        repository.getUserToken(first) shouldBeRight UserToken("user-1")

        repository.getUserToken(second) shouldBeLeft Unit
        repository.setUserToken(second, UserToken("user-2"))
        repository.getUserToken(second) shouldBeRight UserToken("user-2")

        repository.getUserToken(first) shouldBeRight UserToken("user-1")
    }

    test("shift plan tokens are stored independently for each subject") {
        val repository = AuthenticationRepository.InMemory()
        val first = RfbpaPrincipal.Subject("first")
        val second = RfbpaPrincipal.Subject("second")

        repository.getShiftPlanToken(first) shouldBeLeft Unit
        repository.setShiftPlanToken(first, ShiftPlanToken("shift-1"))
        repository.getShiftPlanToken(first) shouldBeRight ShiftPlanToken("shift-1")

        repository.getShiftPlanToken(second) shouldBeLeft Unit
        repository.setShiftPlanToken(second, ShiftPlanToken("shift-2"))
        repository.getShiftPlanToken(second) shouldBeRight ShiftPlanToken("shift-2")

        repository.getShiftPlanToken(first) shouldBeRight ShiftPlanToken("shift-1")
    }

    test("sessions are stored independently for each subject") {
        val repository = AuthenticationRepository.InMemory()
        val first = RfbpaPrincipal.Subject("first")
        val second = RfbpaPrincipal.Subject("second")

        repository.getSession(first) shouldBeLeft Unit
        repository.setSession(first, MithfSession("session-1"))
        repository.getSession(first) shouldBeRight MithfSession("session-1")

        repository.getSession(second) shouldBeLeft Unit
        repository.setSession(second, MithfSession("session-2"))
        repository.getSession(second) shouldBeRight MithfSession("session-2")

        repository.clearSession(first)
        repository.getSession(first) shouldBeLeft Unit
        repository.getSession(second) shouldBeRight MithfSession("session-2")
    }

    test("registering credentials preserves tokens and session") {
        val repository = AuthenticationRepository.InMemory()
        val first = RfbpaPrincipal.Subject("first")
        val second = RfbpaPrincipal.Subject("second")
        val credentials = Credentials("old", "password")
        val session = MithfSession("session")
        listOf(first, second).forEach {
            repository.setCredentials(it, credentials)
            repository.setUserToken(it, UserToken("user"))
            repository.setShiftPlanToken(it, ShiftPlanToken("shift"))
            repository.setSession(it, session)
        }

        HttpClient().use { http ->
            val system = MithfSalarySystem(
                InMemoryHelperReferences(),
                InMemoryShiftReferences(),
                MithfClient(http, MithfConfiguration("http://localhost")),
                repository,
            )
            system.registerCredentials(first, Credentials("new", "password"))
        }

        repository.getCredentials(first) shouldBeRight Credentials("new", "password")
        repository.getUserToken(first) shouldBeRight UserToken("user")
        repository.getShiftPlanToken(first) shouldBeRight ShiftPlanToken("shift")
        repository.getSession(first) shouldBeRight session

        repository.getCredentials(second) shouldBeRight credentials
        repository.getUserToken(second) shouldBeRight UserToken("user")
        repository.getShiftPlanToken(second) shouldBeRight ShiftPlanToken("shift")
        repository.getSession(second) shouldBeRight session
    }
})