package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.raise.either
import dk.rohdef.mithfclient.authentication.*
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.request.LoginRequest
import dk.rohdef.mithfclient.dto.request.ShiftPlanTicketRequest
import dk.rohdef.mithfclient.dto.response.*
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*

class MithfClient(
    private val client: HttpClient,
    configuration: MithfConfiguration,
) {
    private val parser = MithfParser()
    private val log = KotlinLogging.logger { }
    private val urls = Urls(
        configuration.mithf,
        configuration.timeZone,
    )

    suspend fun login(credentials: Credentials): Either<Unit, Pair<MithfSession, UserToken>> = either {
        log.info { "Performing login for: ${credentials.username}" }

        val login = LoginRequest(
            credentials.username,
            credentials.password,
        )

        val response = client.post(urls.mitHfAPI) {
            contentType(ContentType.Application.Json)
            setBody(login)
        }

        log.info { "Login: ${response.status}" }
        val session = response.headers.getAll(HttpHeaders.SetCookie)
            ?.map { parseServerSetCookieHeader(it) }
            ?.firstOrNull { it.name == "vp-sess" }
            ?.let { MithfSession(it.value) }
            ?: error("Missing vp-sess cookie in login response")
        val body: LoginResponse = response.body()
        session to UserToken(body.token)
    }

    suspend fun loginSSO(mithfShiftPlanTicket: MithfShiftPlanTicket, session: MithfSession): Either<Unit, ShiftPlanToken> = either {
        log.info { "Logging in with: $mithfShiftPlanTicket" }

        val loginResult = client.submitForm(
            urls.shiftPlan,
            parameters {
                append("billet", mithfShiftPlanTicket.value)
            },
        ) { header(HttpHeaders.Cookie, "vp-sess=${session.value}") }

        log.info { "Status: ${loginResult.status}" }
        val page = client.get(urls.shiftPlan) { header(HttpHeaders.Cookie, "vp-sess=${session.value}") }

        val response = page.bodyAsText()
        val ssoCredentials = parser.parseSsoCredentials(response)

        ShiftPlanToken(ssoCredentials)
    }

    suspend fun shiftPlanTicket(userToken: UserToken, session: MithfSession): MithfShiftPlanTicket {
        log.info { "Getting shift plan ticket" }

        val ticketRequest = ShiftPlanTicketRequest(userToken.token)

        val response = client.post(urls.mitHfAPI) {
            header(HttpHeaders.Cookie, "vp-sess=${session.value}")
            contentType(ContentType.Application.Json)
            setBody(ticketRequest)
        }

        log.info { "Shift plan ticket: ${response.status}" }
        val body: ShiftPlanTicketResponse = response.body()
        return MithfShiftPlanTicket(body.ticket)
    }

    suspend fun plan(shiftPlanToken: ShiftPlanToken, session: MithfSession): Either<ErrorResponse, PlanResponse> = either {
        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "plan")
                append("tok", shiftPlanToken.value)
                append("fra", "2026-11-30")
                append("til", "2027-01-01")
            },
        ) { header(HttpHeaders.Cookie, "vp-sess=${session.value}") }

        log.info { "Plan response: ${response.status}" }
        when (val body = response.body<PlanResult>()) {
            is PlanResponse -> body
            is ErrorResponse -> raise(body)
        }
    }

    suspend fun createShift(shiftPlanToken: ShiftPlanToken, start: YearWeekDayAtTime, end: YearWeekDayAtTime, session: MithfSession): Either<ErrorResponse, CreateShiftResponse> = either {
        // TODO use well defined formatting
        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "opret")
                append("csrf", shiftPlanToken.value)
                append("dato", start.date.toString())
                append("start", start.time.toString())
                append("slut", end.time.toString())
                append("slutdato", end.date.toString())

                // Might require call to "muligheder"
                append("klient", "2408")
                append("bevilling", "246")
                append("antal", "1")
            },
        ) { header(HttpHeaders.Cookie, "vp-sess=${session.value}") }

        val shiftResponse = when (val body = response.body<CreateShiftResult>()) {
            is CreateShiftResponse -> body
            is ErrorResponse -> raise(body)
        }
        if (shiftResponse.mithfShiftIds.size != 1) {
            log.warn { "Multiple Mithf shift IDs returned: ${shiftResponse.mithfShiftIds}, main ID is ${shiftResponse.mithfShiftId}" }
        }
        shiftResponse

    }

    suspend fun bookShift(shiftPlanToken: ShiftPlanToken, mithfShiftId: MithfShiftId, start: YearWeekDayAtTime, mithfHelperId: MithfHelperId, session: MithfSession): Either<ErrorResponse, BookShiftResponse> = either {
        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "book")
                append("eid", mithfShiftId.value)
                append("vid", mithfHelperId.value)
                append("dato", start.date.toString())
                append("start", start.time.toString())
                append("csrf", shiftPlanToken.value)
            },
        ) { header(HttpHeaders.Cookie, "vp-sess=${session.value}") }

        when (val body = response.body<BookShiftResult>()) {
            is BookShiftResponse -> body
            is ErrorResponse -> raise(body)
        }
    }
}