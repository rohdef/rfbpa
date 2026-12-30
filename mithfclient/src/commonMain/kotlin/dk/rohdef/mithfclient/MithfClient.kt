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
        )

        log.info { "Login: ${response.status}" }
        val session = response.headers.getAll(HttpHeaders.SetCookie)
            ?.map { parseServerSetCookieHeader(it) }
            ?.firstOrNull { it.name == sessionName }
            ?.let { MithfSession(it.value) }
            ?: error("Missing $sessionName cookie in login response")
        session
    }

    suspend fun shiftPlanToken(session: MithfSession): Either<Unit, ShiftPlanToken> = either {
        log.info { "Getting shift plan token" }

        val loginResult = client.get(
            urls.shiftPlan,
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        log.info { "Status: ${loginResult.status}" }

        val response = loginResult.bodyAsText()
        val shiftPlanToken = parser.parseShiftplanToken(response)
            .mapLeft { log.error { it } }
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

    suspend fun plan(
        shiftPlanToken: ShiftPlanToken,
        session: MithfSession
    ): Either<PlanError, PlanResponse> = either {
        val response = client.submitForm(
            urls.shiftPlan,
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
            is ErrorResponse -> raise(body.toPlanError())
        }
    }

    private fun ErrorResponse.toPlanError(): PlanError = when (message) {
        "log ind" -> PlanError.NotAuthenticated
        else -> PlanError.Unknown(message)
    }

    suspend fun helpers(
        session: MithfSession,
        shiftPlanToken: ShiftPlanToken,
    ): Either<HelpersError, HelpersResponse> = either {
        log.info { "Helpers request with session: $session" }
        log.info { "Helpers request with token: $shiftPlanToken" }
        val response = client.submitForm(
            urls.shiftPlanApi,
            parameters {
                append("a", "hjaelperliste")
                append("csrf", shiftPlanToken.value)
            },
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        log.info { "Helpers response: ${response.status}" }
        when (val body = response.body<HelpersResult>()) {
            is HelpersResponse -> body
            is ErrorResponse -> raise(body.toHelpersError())
        }
    }

    private fun ErrorResponse.toHelpersError(): HelpersError = when (message) {
        "log ind" -> HelpersError.NotAuthenticated
        else -> HelpersError.Unknown(message)
    }

    suspend fun options(
        session: MithfSession,
        shiftPlanToken: ShiftPlanToken,
    ): Either<Unit, OptionsResponse> = either {
        log.info { "Helpers request with session: $session" }
        log.info { "Helpers request with token: $shiftPlanToken" }
        val response = client.submitForm(
            urls.shiftPlanApi,
            parameters {
                append("a", "muligheder")
                append("csrf", shiftPlanToken.value)
            },
        ) { header(HttpHeaders.Cookie, "$sessionName=${session.value}") }

        when (val body = response.body<OptionsResult>()) {
            is OptionsResponse -> body
            is ErrorResponse -> {
                log.error { body.message }
                raise(Unit)
            }
        }
    }

    suspend fun createShift(
        session: MithfSession,
        shiftPlanToken: ShiftPlanToken,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime,
        customerId: CustomerId,
        grantId: GrantId,
    ): Either<CreateShiftError, CreateShiftResponse> = either {
        // TODO use well defined formatting
        val response = client.submitForm(
            urls.shiftPlanApi,
            parameters {
                append("a", "opret")
                append("csrf", shiftPlanToken.value)
                append("dato", start.date.toString())
                append("start", start.time.toString())
                append("slut", end.time.toString())
                append("slutdato", end.date.toString())

                append("klient", customerId.value)
                append("bevilling", grantId.value)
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
        session: MithfSession,
        shiftPlanToken: ShiftPlanToken,
        mithfShiftId: MithfShiftId,
        start: YearWeekDayAtTime,
        mithfHelperId: MithfHelperId,
    ): Either<BookShiftError, BookShiftResponse> = either {
        val response = client.submitForm(
            urls.shiftPlanApi,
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