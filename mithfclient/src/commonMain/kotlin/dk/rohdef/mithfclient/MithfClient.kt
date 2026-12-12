package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.raise.either
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.TemponizerTicket
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.request.LoginRequest
import dk.rohdef.mithfclient.dto.request.PlanRequest
import dk.rohdef.mithfclient.dto.request.ShiftPlanTicketRequest
import dk.rohdef.mithfclient.dto.response.BookShiftResponse
import dk.rohdef.mithfclient.dto.response.BookShiftResult
import dk.rohdef.mithfclient.dto.response.CreateShiftResponse
import dk.rohdef.mithfclient.dto.response.CreateShiftResult
import dk.rohdef.mithfclient.dto.response.ErrorResponse
import dk.rohdef.mithfclient.dto.response.LoginResponse
import dk.rohdef.mithfclient.dto.response.PlanResponse
import dk.rohdef.mithfclient.dto.response.PlanResult
import dk.rohdef.mithfclient.dto.response.ShiftPlanTicketResponse
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.datetime.LocalDate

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

    suspend fun login(credentials: Credentials): UserToken {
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
        return UserToken(body.token)
    }

    suspend fun loginSSO(temponizerTicket: TemponizerTicket): String {
        log.info { "Logging in with: $temponizerTicket" }

        val loginResult = client.submitForm(
            urls.shiftPlan,
            parameters {
                append("billet", temponizerTicket.ticket)
            },
        )

        val headers = loginResult.headers
        log.info { "Status: ${loginResult.status}" }
        log.info { "Headers: $headers" }

        val cs = client.cookies(urls.mithf)
        log.info { "Logging in with cookie: $cs" }

        val page = client.get(
            urls.shiftPlan,
        )

        val resp = page.bodyAsText()

        return parser.parseSsoCredentials(resp)
    }

    suspend fun shiftPlanTicket(userToken: UserToken): TemponizerTicket {
        log.info { "Getting shift plan ticket" }

        val ticketRequest = ShiftPlanTicketRequest(userToken.token)

        val response = client.post(urls.mitHfAPI) {
            contentType(ContentType.Application.Json)
            setBody(ticketRequest)
        }

        log.info { "Shift plan ticket: ${response.status}" }
        val body: ShiftPlanTicketResponse = response.body()
        return TemponizerTicket(body.ticket)
    }

    suspend fun plan(temponizerToken: String): Either<ErrorResponse, PlanResponse> = either {
        val request = PlanRequest(
            temponizerToken,
            LocalDate.parse("2026-11-01"),
            LocalDate.parse("2026-12-01"),
        )

        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "plan")
                append("tok", request.token)
                append("fra", "2026-11-30")
                append("til", "2027-01-01")
            },
        )

        log.info { "Plan response: ${response.status}" }
        when (val body = response.body<PlanResult>()) {
            is PlanResponse -> body
            is ErrorResponse -> raise(body)
        }
    }

    suspend fun createShift(temponizerToken: String, start: YearWeekDayAtTime, end: YearWeekDayAtTime): Either<ErrorResponse, CreateShiftResponse> = either {
        // TODO use well defined formatting
        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "opret")
                append("csrf", temponizerToken)
                append("dato", start.date.toString())
                append("start", start.time.toString())
                append("slut", end.time.toString())
                append("slutdato", end.date.toString())

                // Might require call to "muligheder"
                append("klient", "2408")
                append("bevilling", "246")
                append("antal", "1")
            },
        )

        val shiftResponse = when (val body = response.body<CreateShiftResult>()) {
            is CreateShiftResponse -> body
            is ErrorResponse -> raise(body)
        }
        if (shiftResponse.mithfShiftIds.size != 1) {
            log.warn { "Multiple Mithf shift IDs returned: ${shiftResponse.mithfShiftIds}, main ID is ${shiftResponse.mithfShiftId}" }
        }
        shiftResponse

    }

    suspend fun bookShift(temponizerToken: String, mithfShiftId: MithfShiftId, start: YearWeekDayAtTime, mithfHelperId: MithfHelperId): Either<ErrorResponse, BookShiftResponse> = either {
        val response = client.submitForm(
            urls.shiftApi,
            parameters {
                append("a", "book")
                append("eid", mithfShiftId.value)
                append("vid", mithfHelperId.value)
                append("dato", start.date.toString())
                append("start", start.time.toString())
                append("csrf", temponizerToken)
            },
        )

        when (val body = response.body<BookShiftResult>()) {
            is BookShiftResponse -> body
            is ErrorResponse -> raise(body)
        }
    }
}