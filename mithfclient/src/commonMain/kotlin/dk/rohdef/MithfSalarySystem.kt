package dk.rohdef

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.getOrElse
import arrow.core.handleErrorWith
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
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.dto.response.PlanResponse
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

class MithfSalarySystem(
    private val helperReferences: HelperReferences,
    private val shiftReferences: ShiftReferences,
    mithfConfiguration: MithfConfiguration,
    private val authenticationRepository: AuthenticationRepository<Credentials> = AuthenticationRepository.InMemory(),
) : SalarySystemRepository<MithfSalarySystem, Credentials> {
    private val mithfClient = MithfClient(HttpClient(OkHttp) {
        followRedirects = false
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

//        install(HttpRequestRetry) {
//            retryIf(5) { request, response ->
//                request.method != HttpMethod.Post && response.status.value in 500..599
//            }
//            retryOnExceptionIf(5) { request, cause ->
//                if (request.method == HttpMethod.Post) {
//                    false
//                } else {
//                    when (cause) {
//                        is HttpRequestTimeoutException -> true
//                        is ConnectTimeoutException -> true
//                        is SocketTimeoutException -> true
//                        else -> false
//                    }
//                }
//            }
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
    }, mithfConfiguration)

    override fun registerCredentials(
        subject: RfbpaPrincipal.Subject,
        credentials: Credentials,
    ) {
        authenticationRepository.setCredentials(subject, credentials)
    }

    val log = KotlinLogging.logger { }
    private suspend fun ensureLoggedIn(
        subject: RfbpaPrincipal.Subject,
    ): Either<Unit, Pair<MithfSession, ShiftPlanToken>> = either {
        val credentials = authenticationRepository.getCredentials(subject).bind()
        val (session, userToken) = authenticationRepository.getSession(subject)
            .flatMap { s -> authenticationRepository.getUserToken(subject).map { s to it } }
            .handleErrorWith { mithfClient.login(credentials) }
            .bind()
        val shiftPlanToken = authenticationRepository.getShiftPlanToken(subject)
            .handleErrorWith {
                val ticket = mithfClient.shiftPlanTicket(userToken, session)
                mithfClient.loginSSO(ticket, session)
            }
            .bind()

        authenticationRepository.setSession(subject, session)
        authenticationRepository.setUserToken(subject, userToken)
        authenticationRepository.setShiftPlanToken(subject, shiftPlanToken)

        session to shiftPlanToken
    }

    override suspend fun helpers(subject: RfbpaPrincipal.Subject): Either<Unit, List<SalaryHelper>> = either {
        val (session, shiftPlanToken) = ensureLoggedIn(subject).bind()

        val plan = mithfClient.plan(shiftPlanToken, session)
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
        SalaryHelper(helperId, name, helperNumber.value, mithfHelperId.value, email)
    }

    override suspend fun bookShift(
        subject: RfbpaPrincipal.Subject,
        shift: SalaryShift,
        helperId: HelperId,
    ): Either<SalarySystemRepository.BookingError, Unit> = either {
        val (session, shiftPlanToken) = ensureLoggedIn(subject)
            .mapLeft { TODO("Represent missing credentials as a booking error") }
            .bind()

        val shiftReference = shiftReferences.shiftIdToMithfShiftId(shift.shiftId)
            .mapLeft { SalarySystemRepository.BookingError.ShiftNotFound(shift.shiftId) }
            .bind()

        val helperReference = helperReferences.helperById(helperId)
            .mapLeft { SalarySystemRepository.BookingError.HelperNotFound(helperId) }
            .bind()

        mithfClient.bookShift(shiftPlanToken, shiftReference, shift.start, helperReference.mithfHelperId, session)
            .mapLeft { TODO("$it") }
            .bind()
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
        val (session, shiftPlanToken) = ensureLoggedIn(subject)
            .mapLeft { ShiftsError.NotAuthorized }
            .bind()

        log.info { "Creating shift $start to $end" }
        mithfClient.createShift(shiftPlanToken, start, end, session)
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