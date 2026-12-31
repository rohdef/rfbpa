package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.CustomerId
import dk.rohdef.mithfclient.dto.response.GrantId
import dk.rohdef.mithfclient.dto.response.OptionsResponse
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

class OptionsTest : FunSpec({
    suspend fun optionsFor(body: String) = MithfTestHttpServer(body).use { server ->
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }.use { http ->
            MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}"))
                .options(
                    MithfSession("session"),
                    ShiftPlanToken("token"),
                )
        }
    }

    test("options decodes customers and grants") {
        val result = optionsFor(
            """{"ok":true,"muligheder":{"ok":true,"kunder":[{"id":"CUSTOMER-1","navn":"Customer"}],"bevillinger":[{"id":"GRANT-1","navn":"First"},{"id":"GRANT-2","navn":"Second"}],"valgtKunde":"CUSTOMER-1","valgtBevilling":"","tidstyper":[],"perioder":[]}}""",
        )

        result shouldBeRight OptionsResponse(
            OptionsResponse.Options(
                listOf(OptionsResponse.Customer(CustomerId("CUSTOMER-1"), "Customer")),
                CustomerId("CUSTOMER-1"),
                GrantId(""),
                listOf(
                    OptionsResponse.Grant(GrantId("GRANT-1"), "First"),
                    OptionsResponse.Grant(GrantId("GRANT-2"), "Second"),
                ),
            ),
        )
    }

    test("options returns an error response") {
        optionsFor("""{"ok":false,"fejl":"Invalid token"}""") shouldBeLeft Unit
    }

    test("options rejects malformed success data") {
        shouldThrow<JsonConvertException> {
            optionsFor("""{"ok":true,"muligheder":{"kunder":[]}}""")
        }
    }

    test("options rejects a missing ok field") {
        shouldThrow<JsonConvertException> {
            optionsFor("""{"fejl":"error"}""")
        }
    }
})