package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.CreateShiftResponse
import dk.rohdef.mithfclient.dto.response.CustomerId
import dk.rohdef.mithfclient.dto.response.GrantId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeekDay
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.JsonConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json

class CreateShiftTest : FunSpec({
    suspend fun createShiftFor(body: String) = MithfTestHttpServer(body).use { server ->
        HttpClient(CIO) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }.use { http ->
            val day = YearWeekDay.parseUnsafe("2026-W50-5")
            MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}"))
                .createShift(
                    MithfSession("session"),
                    ShiftPlanToken("token"),
                    YearWeekDayAtTime(day, LocalTime(11, 0)),
                    YearWeekDayAtTime(day, LocalTime(15, 0)),
                    CustomerId("CUSTOMER-1"),
                    GrantId("GRANT-1"),
                )
        }
    }

    test("create shift decodes a successful response") {
        createShiftFor("""{"ok":true,"eid":"123","eids":["123"]}""") shouldBeRight
            CreateShiftResponse(MithfShiftId("123"), listOf(MithfShiftId("123")))
    }

    test("create shift returns an error response even when HTTP status is successful") {
        for (ok in listOf("false", "\"false\"")) {
            createShiftFor("""{"ok":$ok,"fejl":"Invalid token"}""") shouldBeLeft
                CreateShiftError.InvalidToken(
                    YearWeekDayAtTime(YearWeekDay.parseUnsafe("2026-W50-5"), LocalTime(11, 0)),
                    YearWeekDayAtTime(YearWeekDay.parseUnsafe("2026-W50-5"), LocalTime(15, 0)),
                )
        }
    }

    test("create shift preserves unknown server errors") {
        createShiftFor("""{"ok":false,"fejl":"Some other error"}""") shouldBeLeft
            CreateShiftError.Unknown("Some other error")
    }

    test("create shift rejects missing, null, and invalid ok fields") {
        listOf("""{"fejl":"error"}""", """{"ok":null,"fejl":"error"}""", """{"ok":"howdy","fejl":"error"}""").forEach { body ->
            shouldThrow<JsonConvertException> { createShiftFor(body) }
        }
    }
})