package dk.rohdef

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.getOrElse
import arrow.core.handleErrorWith
import arrow.core.raise.either
import arrow.core.raise.ensure
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_helper.SalaryHelper
import dk.rohdef.helperplanning.salary_shifts.SalaryWeekPlan
import dk.rohdef.helperplanning.shifts.HelperBooking
import dk.rohdef.helperplanning.shifts.Shift
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.helperplanning.shifts.ShiftsError
import dk.rohdef.mithfclient.CreateShiftError
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.authentication.MithfSession
import dk.rohdef.mithfclient.authentication.ShiftPlanToken
import dk.rohdef.mithfclient.dto.response.HelpersResponse
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging

class MithfSalarySystem(
    private val helperReferences: HelperReferences,
    private val shiftReferences: ShiftReferences,
    private val mithfClient:  MithfClient,
    private val authenticationRepository: AuthenticationRepository<Credentials> = AuthenticationRepository.InMemory(),
) : SalarySystemRepository<MithfSalarySystem, Credentials> {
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
        log.info { "Ensuring logged in for $subject" }
        val userToken = authenticationRepository.getUserToken(subject)
            .handleErrorWith {
                val credentials = authenticationRepository.getCredentials(subject).bind()
                mithfClient.login(credentials)
            }
            .bind()
        val session = authenticationRepository.getSession(subject)
            .handleErrorWith {
                val ticket = mithfClient.shiftPlanTicket(userToken)
                mithfClient.activateSession(ticket)
            }
            .bind()

        val shiftPlanToken = authenticationRepository.getShiftPlanToken(subject)
            .handleErrorWith {
                log.info { "Shift plan token not found for $subject, fetching new one" }
                mithfClient.shiftPlanToken(session)
            }
            .bind()

        authenticationRepository.setSession(subject, session)
        authenticationRepository.setUserToken(subject, userToken)
        authenticationRepository.setShiftPlanToken(subject, shiftPlanToken)

        session to shiftPlanToken
    }

    override suspend fun helpers(subject: RfbpaPrincipal.Subject): Either<Unit, List<SalaryHelper>> = either {
        log.info { "Fetching salary helpers" }
        val [session, shiftPlanToken] = ensureLoggedIn(subject).bind()

        val helpers = mithfClient.helpers(
            session,
            shiftPlanToken,
        )
            .mapLeft { log.error { "$it" } }
            .bind()

        helpers.groups
            .flatMap { it.helpers }
            .map { it.toSalaryHelper().bind() }
    }



    internal suspend fun HelpersResponse.HelperResponse.toSalaryHelper(): Either<Unit, SalaryHelper> = either {
        val helperId = helperReferences.helperByMithfHelperId(mithfHelperId)
            .map { it.helperId }
            .getOrElse {
                val mapping = HelperIdMapping(HelperId.generateId(), helperNumber, mithfHelperId)
                helperReferences.saveHelperReference(mapping).mapLeft { }.bind()
            }
        SalaryHelper(helperId, name, helperNumber.value, mithfHelperId.value, email)
    }

    override suspend fun bookShift(
        subject: RfbpaPrincipal.Subject,
        shift: Shift,
        helperId: HelperId,
    ): Either<SalarySystemRepository.BookingError, Unit> = either {
        val [session, shiftPlanToken] = ensureLoggedIn(subject)
            .mapLeft { TODO("Represent missing credentials as a booking error") }
            .bind()

        val shiftId = shift.shiftId
        val shiftReference = shiftReferences.shiftIdToMithfShiftId(shiftId)
            .mapLeft { SalarySystemRepository.BookingError.ShiftNotFound(shiftId) }
            .bind()

        val helperReference = helperReferences.helperById(helperId)
            .mapLeft { SalarySystemRepository.BookingError.HelperNotFound(helperId) }
            .bind()

        val shiftIdBooked = mithfClient.bookShift(
            session,
            shiftPlanToken,
            shiftReference,
            shift.start,
            helperReference.mithfHelperId,
        )
            .mapLeft { TODO("$it") }
            .bind()
        log.info { "Mithf confirmed booking for shift $shiftIdBooked" }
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
    ): Either<ShiftsError, Shift> = either {
        val [session, shiftPlanToken] = ensureLoggedIn(subject)
            .mapLeft { ShiftsError.NotAuthorized }
            .bind()

        val options = mithfClient.options(session, shiftPlanToken)
            .mapLeft { ShiftsError.Unknown("Could not retrieve shift options") }
            .bind()
            .options

        ensure(options.customers.size == 1) {
            ShiftsError.Unknown("Multiple customers found, only one expected")
        }
        if (options.grants.isEmpty()) {
            TODO("Expected at least one grant")
        }

        log.info { "Creating shift $start to $end" }
        mithfClient.createShift(
            session,
            shiftPlanToken,
            start,
            end,
            options.customers.single().id,
            options.grants.last().id,
        )
            .mapLeft {
                log.error { "Could not create shift $start to $end. $it" }
                it.toShiftsError()
            }
            .flatMap { response ->
                Shift.create(
                    HelperBooking.NoBooking,
                    shiftIdFor(response.mithfShiftId).getOrElse { error("Failed to save shift reference") },
                    start,
                    end,
                    listOf(),
                    listOf(),
                )
                .mapLeft {
                    log.error { "Could not create shift $start to $end. $it" }
                    it.toShiftsError()
                }
            }
            .bind()
    }

    private fun Shift.ShiftError.toShiftsError() = when (this) {
        Shift.ShiftError.IllnessReferenceWithoutIllnessRegistration -> TODO()
        Shift.ShiftError.IllnessRegistrationWithoutBooking -> TODO()
        is Shift.ShiftError.StartAfterEnd -> ShiftsError.Unknown("Shift start after end - $this")
    }

    private fun CreateShiftError.toShiftsError() = when (this) {
        is CreateShiftError.InvalidToken -> ShiftsError.NotAuthorized
        is CreateShiftError.Unknown -> ShiftsError.Unknown(message)
    }

    internal suspend fun shiftIdFor(mithfShiftId: MithfShiftId): Either<Unit, ShiftId> = either {
        shiftReferences.mithfShiftIdToShiftId(mithfShiftId).getOrElse {
            val shiftId = ShiftId.generateId()
            shiftReferences.saveShiftReference(mithfShiftId, shiftId).mapLeft { }.bind()
            shiftId
        }
    }
}