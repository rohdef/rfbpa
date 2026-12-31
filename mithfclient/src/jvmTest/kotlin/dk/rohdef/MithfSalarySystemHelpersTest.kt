package dk.rohdef

import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_helper.SalaryHelper
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.MithfTestHttpServer
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.InMemoryHelperReferences
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import dk.rohdef.mithfclient.shift.InMemoryShiftReferences
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class MithfSalarySystemHelpersTest : FunSpec({
    val subject = RfbpaPrincipal.Subject("subject")

    suspend fun withSystem(body: String, block: suspend (MithfSalarySystem, InMemoryHelperReferences) -> Unit) {
        val authentication = AuthenticationRepository.InMemory()
        authentication.setUserToken(subject, UserToken("user"))
        authentication.setSession(subject, MithfSession("session"))
        authentication.setShiftPlanToken(subject, ShiftPlanToken("token"))

        MithfTestHttpServer(body).use { server ->
            HttpClient(CIO) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }.use { http ->
                val references = InMemoryHelperReferences()
                val system = MithfSalarySystem(
                    references,
                    InMemoryShiftReferences(),
                    MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}")),
                    authentication,
                )
                block(system, references)
            }
        }
    }

    test("helpers reuses and creates references across groups") {
        val body = """{"ok":true,"grupper":[{"navn":"Fixed","hjaelpere":[{"nr":"1","vid":"11","navn":"Existing","mobil":"123","mail":"existing@example.test","norm":20}]},{"navn":"Relief","hjaelpere":[{"nr":"2","vid":"22","navn":"New","mobil":"456","mail":"new@example.test","norm":null}]}]}"""

        withSystem(body) { system, references ->
            val existingId = HelperId.generateId()
            references.saveHelperReference(
                HelperIdMapping(existingId, MithfHelperNumber("1"), MithfHelperId("11")),
            )

            val first = system.helpers(subject).shouldBeRight()
            val newId = references.helperByMithfHelperId(MithfHelperId("22")).shouldBeRight().helperId
            val expected = listOf(
                SalaryHelper(existingId, "Existing", "1", "11", "existing@example.test"),
                SalaryHelper(newId, "New", "2", "22", "new@example.test"),
            )
            system.helpers(subject) shouldBeRight expected
            first shouldBe expected
        }
    }

    test("helpers returns an error when the endpoint rejects authentication") {
        withSystem("""{"ok":false,"fejl":"log ind"}""") { system, _ ->
            system.helpers(subject) shouldBeLeft Unit
        }
    }
})