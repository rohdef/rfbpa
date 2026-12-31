package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.HelpersResponse
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.maps.shouldContainExactly
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.JsonConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class HelpersTest : FunSpec({
    suspend fun helpersFor(body: String) = MithfTestHttpServer(body).use { server ->
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }.use { http ->
            MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}"))
                .helpers(
                    ShiftPlanToken("token"),
                    MithfSession("session"),
                )
        }
    }

    test("helpers decodes empty groups") {
        val result = helpersFor("""{"ok":true,"grupper":[]}""")

        result shouldBeRight HelpersResponse(emptyList())
    }

    test("helpers decodes groups and helper fields") {
        val result = helpersFor(
            """{"ok":true,"grupper":[{"navn":"First","hjaelpere":[{"navn":"Alice","nr":"1","vid":"101","mobil":"123","mail":"alice@example.test","norm":37}]},{"navn":"Second","hjaelpere":[{"navn":"Bob","nr":"2","vid":"102","mobil":"456","mail":"bob@example.test","norm":null}]}]}""",
        )

        val response: HelpersResponse = result.shouldBeRight()
        response.helpersByGroup shouldContainExactly mapOf(
            "First" to listOf(
                HelpersResponse.HelperResponse(
                    "Alice",
                    MithfHelperNumber("1"),
                    MithfHelperId("101"),
                    "123",
                    "alice@example.test",
                ),
            ),
            "Second" to listOf(
                HelpersResponse.HelperResponse(
                    "Bob",
                    MithfHelperNumber("2"),
                    MithfHelperId("102"),
                    "456",
                    "bob@example.test",
                ),
            ),
        )
    }

    test("helpers reports when authentication is required") {
        val result = helpersFor("""{"ok":false,"fejl":"log ind"}""")

        result shouldBeLeft HelpersError.NotAuthenticated
    }

    test("helpers returns an unknown error even when HTTP status is successful") {
        val result = helpersFor("""{"ok":false,"fejl":"Invalid token"}""")

        result shouldBeLeft HelpersError.Unknown("Invalid token")
    }

    test("helpers accepts a string false ok field") {
        val result = helpersFor("""{"ok":"false","fejl":"Invalid token"}""")

        result shouldBeLeft HelpersError.Unknown("Invalid token")
    }

    test("helpers response rejects malformed success data") {
        shouldThrow<JsonConvertException> {
            helpersFor("""{"ok":true,"grupper":"invalid"}""")
        }
    }

    test("helpers response rejects a missing ok field") {
        shouldThrow<JsonConvertException> {
            helpersFor("""{"fejl":"error"}""")
        }
    }

    test("helpers response rejects a null ok field") {
        shouldThrow<JsonConvertException> {
            helpersFor("""{"ok":null,"fejl":"error"}""")
        }
    }

    test("helpers response rejects an invalid ok field") {
        shouldThrow<JsonConvertException> {
            helpersFor("""{"ok":"howdy","fejl":"error"}""")
        }
    }
})