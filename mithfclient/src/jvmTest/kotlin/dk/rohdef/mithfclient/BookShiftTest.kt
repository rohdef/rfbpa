package dk.rohdef.mithfclient

import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.BookShiftResponse
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeekDay
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json

class BookShiftTest : FunSpec({
    suspend fun bookShiftFor(body: String) = MithfTestHttpServer(body).use { server ->
        HttpClient(CIO) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }.use { http ->
            val day = YearWeekDay.parseUnsafe("2026-W50-5")
            MithfClient(http, MithfConfiguration("http://127.0.0.1:${server.address.port}"))
                .bookShift(
                    ShiftPlanToken("token"),
                    MithfShiftId("568190"),
                    YearWeekDayAtTime(day, LocalTime(11, 0)),
                    MithfHelperId("42"),
                    MithfSession("session"),
                )
        }
    }

    test("book shift decodes numeric and string identifiers") {
        for (id in listOf("568190", "\"568190\"")) {
            val result = bookShiftFor("""{"ok":true,"eid":$id}""")
            result shouldBeRight BookShiftResponse(MithfShiftId("568190"))
        }
    }

    test("book shift returns errors from a successful HTTP response") {
        for (ok in listOf("false", "\"false\"")) {
            val result = bookShiftFor("""{"ok":$ok,"fejl":"Invalid token"}""")
            result shouldBeLeft BookShiftError.InvalidToken(
                MithfShiftId("568190"),
                MithfHelperId("42"),
            )
        }
    }

    test("book shift preserves unknown server errors") {
        bookShiftFor("""{"ok":false,"fejl":"Some other error"}""") shouldBeLeft
            BookShiftError.Unknown("Some other error")
    }

    test("book shift rejects missing, null, and invalid ok fields") {
        listOf("""{"fejl":"error"}""", """{"ok":null}""", """{"ok":"howdy"}""").forEach { body ->
            shouldThrow<JsonConvertException> { bookShiftFor(body) }
        }
    }
})