package dk.rohdef

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_helper.SalaryHelper
import dk.rohdef.helperplanning.salary_shifts.SalaryBooking
import dk.rohdef.helperplanning.salary_shifts.SalaryShift
import dk.rohdef.helperplanning.salary_shifts.SalaryWeekPlan
import dk.rohdef.helperplanning.shifts.Shift
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.helperplanning.shifts.ShiftsError
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.UserToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.CreateShiftResponse
import dk.rohdef.mithfclient.dto.response.PlanResponse
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.cookies.*
import io.ktor.http.HttpMethod
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import sun.jvm.hotspot.runtime.PerfMemory.start

class MithfSalarySystem(
    private val helperReferences: HelperReferences,
    private val shiftReferences: ShiftReferences,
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

        install(DefaultRequest) {}

        install(UserAgent) {
            agent = "RfBpa v0.0.1"
        }

        install(HttpRequestRetry) {
            retryIf(5) { request, response ->
                request.method != HttpMethod.Post && response.status.value in 500..599
            }
            retryOnExceptionIf(5) { request, cause ->
                if (request.method == HttpMethod.Post) {
                    false
                } else {
                    when (cause) {
                        is HttpRequestTimeoutException -> true
                        is ConnectTimeoutException -> true
                        is SocketTimeoutException -> true
                        else -> false
                    }
                }
            }
            exponentialDelay()

            modifyRequest { request ->
                request.headers.append("x-retry-count", retryCount.toString())
            }
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 2000
            connectTimeoutMillis = 500
            socketTimeoutMillis = 500
        }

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
            .map { it.toSalaryHelper().bind() }
    }

    internal suspend fun PlanResponse.HelperResponse.toSalaryHelper(): Either<Unit, SalaryHelper> = either {
        val helperId = helperReferences.helperByMithfHelperId(mithfHelperId)
            .map { it.helperId }
            .getOrElse {
                val mapping = HelperIdMapping(HelperId.generateId(), helperNumber, mithfHelperId)
                helperReferences.saveHelperReference(mapping).bind()
            }
        SalaryHelper(helperId.value, name, helperNumber.value, mithfHelperId.value, email)
    }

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
    ): Either<ShiftsError, SalaryShift> = either {
        ensureLoggedIn(subject)

        log.info { "Creating shift $start to $end" }
        mithfClient.createShift(temponizerToken!!, start, end)
            .mapLeft { TODO() }
            .map { response ->
                SalaryShift(
                    SalaryBooking.NoBooking,
                    shiftIdFor(response.mithfShiftId).getOrElse { error("Failed to save shift reference") },
                    start,
                    end,
                )
            }
            .bind()
    }

    internal suspend fun shiftIdFor(mithfShiftId: MithfShiftId): Either<Unit, ShiftId> = either {
        shiftReferences.mithfShiftIdToShiftId(mithfShiftId).getOrElse {
            val shiftId = ShiftId.generateId()
            shiftReferences.saveShiftReference(mithfShiftId, shiftId).bind()
            shiftId
        }
    }
}