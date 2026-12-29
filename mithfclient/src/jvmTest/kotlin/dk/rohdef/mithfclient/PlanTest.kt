package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.PlanResponse
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.JsonConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class PlanTest : FunSpec({
    suspend fun planFor(body: String) = MithfTestHttpServer(body).use { server ->
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }.use { http ->
            MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}"))
                .plan(ShiftPlanToken("token"), MithfSession("session"))
        }
    }

    test("plan decodes a successful response") {
        val result = planFor("""{"ok":true,"hjlist":{"grupper":[]}}""")

        result shouldBeRight PlanResponse(PlanResponse.HelperDetailResponse(emptyList()))
    }

    test("plan returns an error response even when HTTP status is successful") {
        val result = planFor("""{"ok":false,"fejl":"Invalid token"}""")

        result shouldBeLeft PlanError.Unknown("Invalid token")
    }

    test("plan reports when authentication is required") {
        val result = planFor("""{"ok":false,"fejl":"log ind"}""")

        result shouldBeLeft PlanError.NotAuthenticated
    }

    test("plan accepts a string false ok field") {
        val result = planFor("""{"ok":"false","fejl":"Invalid token"}""")

        result shouldBeLeft PlanError.Unknown("Invalid token")
    }

    test("plan response rejects a missing ok field") {
        shouldThrow<JsonConvertException> {
            planFor("""{"fejl":"error"}""")
        }
    }

    test("plan response rejects a null ok field") {
        shouldThrow<JsonConvertException> {
            planFor("""{"ok":null,"fejl":"error"}""")
        }
    }

    test("plan response rejects an invalid ok field") {
        shouldThrow<JsonConvertException> {
            planFor("""{"ok":"howdy","fejl":"error"}""")
        }
    }
})