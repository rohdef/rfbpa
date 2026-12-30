package dk.rohdef

import com.sun.net.httpserver.HttpServer
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.shifts.ShiftsError
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.helper.InMemoryHelperReferences
import dk.rohdef.mithfclient.shift.InMemoryShiftReferences
import dk.rohdef.rfweeks.YearWeekDay
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.parseQueryString
import io.ktor.serialization.kotlinx.json.json
import java.net.InetSocketAddress
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json

class MithfSalarySystemCreateShiftTest : FunSpec({
    val subject = RfbpaPrincipal.Subject("subject")
    val day = YearWeekDay.parseUnsafe("2026-W50-5")
    val start = YearWeekDayAtTime(day, LocalTime(11, 0))
    val end = YearWeekDayAtTime(day, LocalTime(15, 0))

    suspend fun createShift(options: String) = run {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val form = parseQueryString(exchange.requestBody.readBytes().decodeToString())
            val response = when {
                form["a"] == "muligheder" -> options
                form["a"] == "opret" && form["klient"] == "CUSTOMER-1" && form["bevilling"] == "GRANT-2" ->
                    """{"ok":true,"eid":"SHIFT-1","eids":["SHIFT-1"]}"""
                else -> """{"ok":false,"fejl":"Unexpected request"}"""
            }.encodeToByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()

        try {
            HttpClient(CIO) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }.use { http ->
                val authentication = AuthenticationRepository.InMemory()
                authentication.setUserToken(subject, UserToken("user"))
                authentication.setSession(subject, MithfSession("session"))
                authentication.setShiftPlanToken(subject, ShiftPlanToken("token"))
                val system = MithfSalarySystem(
                    InMemoryHelperReferences(),
                    InMemoryShiftReferences(),
                    MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}")),
                    authentication,
                )

                system.createShift(subject, start, end)
            }
        } finally {
            server.stop(0)
        }
    }

    test("create shift uses the only customer and last grant") {
        createShift("""{"ok":true,"muligheder":{"kunder":[{"id":"CUSTOMER-1","navn":"Customer"}],"bevillinger":[{"id":"GRANT-1","navn":"First"},{"id":"GRANT-2","navn":"Second"}],"valgtKunde":"CUSTOMER-1","valgtBevilling":""}}""").shouldBeRight()
    }

    test("create shift reports an options error") {
        createShift("""{"ok":false,"fejl":"error"}""") shouldBeLeft
            ShiftsError.Unknown("Could not retrieve shift options")
    }

    test("create shift requires exactly one customer") {
        for (customers in listOf("[]", """[{"id":"CUSTOMER-1","navn":"First"},{"id":"CUSTOMER-2","navn":"Second"}]""")) {
            shouldThrow<NotImplementedError> {
                createShift("""{"ok":true,"muligheder":{"kunder":$customers,"bevillinger":[{"id":"GRANT-2","navn":"Grant"}],"valgtKunde":"","valgtBevilling":""}}""")
            }
        }
    }

    test("create shift requires a grant") {
        shouldThrow<NotImplementedError> {
            createShift("""{"ok":true,"muligheder":{"kunder":[{"id":"CUSTOMER-1","navn":"Customer"}],"bevillinger":[],"valgtKunde":"","valgtBevilling":""}}""")
        }
    }
})