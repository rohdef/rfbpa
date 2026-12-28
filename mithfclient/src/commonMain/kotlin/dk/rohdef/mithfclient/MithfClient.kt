package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.raise.either
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.MithfShiftPlanTicket
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.authentication.UserToken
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
    private val sessionName = "drift_bsess"

    suspend fun login(credentials: Credentials): Either<Unit, UserToken> = either {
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
        val body: LoginResponse = response.body()
        UserToken(body.token)
    }

    suspend fun activateSession(mithfShiftPlanTicket: MithfShiftPlanTicket): Either<Unit, MithfSession> = either {
        log.info { "Logging in with: $mithfShiftPlanTicket" }

        val response = client.submitForm(
            urls.shiftPlan,
            parameters {
                append("indlejret", "1")
                append("tema", "lys")
                append("billet", mithfShiftPlanTicket.value)
            },
        ) {
            header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,image/jxl,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7")
            header(HttpHeaders.AcceptLanguage, "en-GB,en-US;q=0.9,en;q=0.8")
        }

        log.info { "Login: ${response.status}" }
        val session = response.headers.getAll(HttpHeaders.SetCookie)
            ?.map { parseServerSetCookieHeader(it) }
            ?.firstOrNull { it.name == sessionName }
            ?.let { MithfSession(it.value) }
            ?: error("Missing $sessionName cookie in login response")
        session
    }

    suspend fun shiftPlanToken(session: MithfSession): Either<Unit, ShiftPlanToken> = either {
        log.info { "Logging in with: $session" }

        val loginResult = client.get(
            urls.shiftPlan,
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        log.info { "Status: ${loginResult.status}" }
        val page = client.get(urls.shiftPlan)

        val response = page.bodyAsText()
        val shiftPlanToken = parser.parseShiftplanToken(response)
            .bind()

        ShiftPlanToken(shiftPlanToken)
    }

    suspend fun shiftPlanTicket(userToken: UserToken): MithfShiftPlanTicket {
        log.info { "Getting shift plan ticket" }

        val ticketRequest = ShiftPlanTicketRequest(userToken.token)

        val response = client.post(urls.mitHfAPI) {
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
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        log.info { "Plan response: ${response.status}" }
        when (val body = response.body<PlanResult>()) {
            is PlanResponse -> body
            is ErrorResponse -> raise(body)
        }
    }

    suspend fun createShift(
        shiftPlanToken: ShiftPlanToken,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime,
        session: MithfSession,
    ): Either<CreateShiftError, CreateShiftResponse> = either {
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
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        val shiftResponse = when (val body = response.body<CreateShiftResult>()) {
            is CreateShiftResponse -> body
            is ErrorResponse -> raise(
                when (body.message) {
                    "Invalid token" -> CreateShiftError.InvalidToken(start, end)
                    else -> CreateShiftError.Unknown(body.message)
                },
            )
        }
        if (shiftResponse.mithfShiftIds.size != 1) {
            log.warn { "Multiple Mithf shift IDs returned: ${shiftResponse.mithfShiftIds}, main ID is ${shiftResponse.mithfShiftId}" }
        }
        shiftResponse

    }

    suspend fun bookShift(
        shiftPlanToken: ShiftPlanToken,
        mithfShiftId: MithfShiftId,
        start: YearWeekDayAtTime,
        mithfHelperId: MithfHelperId,
        session: MithfSession
    ): Either<BookShiftError, BookShiftResponse> = either {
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
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        when (val body = response.body<BookShiftResult>()) {
            is BookShiftResponse -> body
            is ErrorResponse -> raise(
                when (body.message) {
                    "Invalid token" -> BookShiftError.InvalidToken(
                        mithfShiftId,
                        mithfHelperId,
                    )
                    else -> BookShiftError.Unknown(body.message)
                },
            )
        }
    }
}