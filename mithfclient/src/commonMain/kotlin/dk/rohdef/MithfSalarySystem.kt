package dk.rohdef

import arrow.core.Either
import arrow.core.raise.either
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_helper.SalaryHelper
import dk.rohdef.helperplanning.salary_shifts.SalaryShift
import dk.rohdef.helperplanning.salary_shifts.SalaryWeekPlan
import dk.rohdef.helperplanning.shifts.Shift
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.helperplanning.shifts.ShiftsError
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.PlanResponse
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.cookies.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class MithfSalarySystem(
    mithfConfiguration: MithfConfiguration,
) : SalarySystemRepository {
    // TODO handle crendtials properly
    private var credentials: Credentials? = null
    private var userToken: UserToken? = null
    private var temponizerToken: String? = null

    private val client = HttpClient(CIO) {
        install(HttpCookies)
//        install(Logging) {
//            level = LogLevel.ALL
//        }
//        install(KtorToCurl) {
//            logger = CurlLogger.console()
//        }

        install(DefaultRequest) {
            // default url - add this soon
//            url("https://ktor.io/docs/")
        }

        install(UserAgent) {
            agent = "RfBpa v0.0.1"
        }

//        install(HttpRequestRetry) {
//            retryOnServerErrors(5)
//            retryOnExceptionIf(5) { _, cause -> cause is HttpRequestTimeoutException }
//            retryOnExceptionIf(5) { _, cause -> cause is ConnectTimeoutException }
//            retryOnExceptionIf(5) { _, cause -> cause is SocketTimeoutException }
//            exponentialDelay()
//
//            modifyRequest { request ->
//                request.headers.append("x-retry-count", retryCount.toString())
//            }
//        }
//        install(HttpTimeout) {
//            requestTimeoutMillis = 2000
//            connectTimeoutMillis = 500
//            socketTimeoutMillis = 500
//        }

        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }
    private val mithfClient = MithfClient(
        client,
        mithfConfiguration,
    )

    fun registerCredentials(
        subject: RfbpaPrincipal.Subject,
        credentials: Credentials,
    ) {
        this.credentials = credentials
    }

    val log = KotlinLogging.logger { }
    private suspend fun ensureLoggedIn(
        subject: RfbpaPrincipal.Subject,
    ) {
        if (userToken == null) {
            userToken = mithfClient.login(credentials!!)
        }

        val temponizerCredentials = mithfClient.shiftPlanTicket(userToken!!)
        val tok = mithfClient.loginSSO(temponizerCredentials)
        // TODO this needs a lot better
        log.info { "Logged in with token: $tok" }
        temponizerToken = tok
    }

    override suspend fun helpers(subject: RfbpaPrincipal.Subject): Either<Unit, List<SalaryHelper>> = either {
        ensureLoggedIn(subject)

        val plan = mithfClient.plan(temponizerToken!!)
            .mapLeft { }
            .bind()

        plan.helpers
            .groups
            .flatMap { it.helpers }
            .map { it.toSalaryHelper() }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun PlanResponse.HelperResponse.toSalaryHelper(): SalaryHelper = SalaryHelper(
        Uuid.generateV4(),
        this.name,
        this.helperNumber,
        this.tempId,
        this.email
    )

    override suspend fun bookShift(
        subject: RfbpaPrincipal.Subject,
        shiftId: ShiftId,
        helperId: HelperId
    ): Either<SalarySystemRepository.BookingError, Unit> {
        ensureLoggedIn(subject)

        TODO("Not yet implemented")
    }

    override suspend fun reportIllness(
        subject: RfbpaPrincipal.Subject,
        shift: Shift,
        replacementShiftId: ShiftId
    ): Either<SalarySystemRepository.RegisterIllnessError, Unit> {
        ensureLoggedIn(subject)
        TODO("Not yet implemented")
    }

    override suspend fun unbookShift(
        subject: RfbpaPrincipal.Subject,
        shiftId: ShiftId
    ): Either<SalarySystemRepository.BookingError, Unit> {
        ensureLoggedIn(subject)
        TODO("Not yet implemented")
    }

    override suspend fun shifts(
        subject: RfbpaPrincipal.Subject,
        yearWeek: YearWeek
    ): Either<ShiftsError, SalaryWeekPlan> {
        ensureLoggedIn(subject)
        TODO("Not yet implemented")
    }

    override suspend fun createShift(
        subject: RfbpaPrincipal.Subject,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime
    ): Either<ShiftsError, SalaryShift> {
        ensureLoggedIn(subject)

        log.info { "Creating shift $start to $end" }
        mithfClient.createShift(temponizerToken!!, start, end)
        TODO("Not yet implemented")
    }
}