package dk.rohdef.helperplanning.shifts

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.ShiftRepository
import dk.rohdef.helperplanning.WeekSynchronizationRepository
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.shifts.WeekPlanServiceError.*
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging

class ShiftsServiceImplementation(
    private val salarySystem: SalarySystemRepository<*, *>,
    private val shiftRepository: ShiftRepository,
    private val weekSynchronizationRepository: WeekSynchronizationRepository,
) : ShiftsService {
    private val log = KotlinLogging.logger {}

    override suspend fun shiftById(
        principal: RfbpaPrincipal,
        shiftId: ShiftId
    ): Either<WeekPlanServiceError, Shift> = either {
        ensureRole(
            principal,
            RfbpaPrincipal.RfbpaRoles.SHIFT_ADMIN,
            WeekPlanServiceError::InsufficientPermissions,
        )

        val shift = shiftRepository.byId(principal.subject, shiftId)
            .mapLeft { WeekPlanServiceError.ShiftMissingInShiftSystem(shiftId) }.bind()

        shift
    }

    override suspend fun createShift(
        principal: RfbpaPrincipal,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime,
        booking: HelperBooking
    ): Either<WeekPlanServiceError, Shift> = either {
        val salarayShift = salarySystem.createShift(principal.subject, start, end)
            .mapLeft {
                log.error { "Could not create shift $start -- $end for $booking. $it" }
                it.toWeekPlanServiceError()
            }
            .bind()
        if (booking is HelperBooking.Booked) {
            salarySystem.bookShift(principal.subject, salarayShift, booking.helper)
                .mapLeft {
                    log.error { ("Could not book helper (${booking.helper}) for shift ${salarayShift.shiftId}") }
                    it.toWeekPlanServiceError()
                }
                .bind()
        }
        val shift = Shift.create(
            booking,
            salarayShift.shiftId,
            start,
            end,
            listOf(),
            listOf(),
        ).mapLeft {
            log.error { "Could not create shift instance with: $booking. $it" }
            it.toServiceError()
        }.bind()

        shiftRepository.createOrUpdate(principal.subject, shift)
            .mapLeft {
                log.error { "Could not update shift database with: $shift. $it" }
                it.toWeekPlanServiceError()
            }
            .bind()
    }

    private fun ShiftsError.toWeekPlanServiceError(): WeekPlanServiceError = when (this) {
        ShiftsError.NotAuthorized -> AccessDeniedToSalarySystem
        is ShiftsError.ShiftNotFound -> ShiftMissingInShiftSystem(this.shiftId)
        is ShiftsError.Unknown -> Unknown(message)
    }

    private fun SalarySystemRepository.BookingError.toWeekPlanServiceError() = when(this) {
        is SalarySystemRepository.BookingError.HelperNotFound -> WeekPlanServiceError.HelperNotFound(this.helperId)
        is SalarySystemRepository.BookingError.ShiftNotFound -> WeekPlanServiceError.ShiftMissingInSalarySystem(this.shiftId)
    }

    override suspend fun bookShift(
        principal: RfbpaPrincipal,
        shift: Shift,
        helperId: HelperId,
    ): Either<WeekPlanServiceError, Unit> = either {
        val shiftId = shift.shiftId
        salarySystem.bookShift(principal.subject, shift, helperId)
            .mapLeft { TODO("Could not book helper (${helperId}) for shift ${shiftId}") }
            .bind()
    }

    override suspend fun reportIllness(
        principal: RfbpaPrincipal,
        shiftId: ShiftId,
    ): Either<WeekPlanServiceError, Shift> = either {
        val currentShift = shiftRepository.byId(principal.subject, shiftId)
            .mapLeft { it.toServiceError() }.bind()

        ensure(currentShift.helperBooking is HelperBooking.Booked) {
            WeekPlanServiceError.ShiftMustBeBooked(shiftId)
        }

        val illnessRegistrations = currentShift.registrations.filter { it == Registration.Illness }
        if (illnessRegistrations.isEmpty()) {
            weekSynchronizationRepository.markPossiblyOutOfDate(principal.subject, currentShift.start.yearWeek)

            val replacementShift = createReplacementShift(principal.subject, currentShift).bind()
            reportAndRegisterIllness(principal.subject, currentShift, replacementShift.shiftId).bind()

            shiftRepository.byId(principal.subject, replacementShift.shiftId)
                .mapLeft { it.toServiceError() }
                .bind()
        } else {
            // TODO logic flaw - what happens if there's more than one
            // TODO logic flaw - can we accept 0 in this scenario
            currentShift.references
                .filterIsInstance<Reference.From>()
                .filter { it.linkType == Reference.LinkType.ILLNESS }
                .map {
                    shiftRepository.byId(principal.subject, it.id)
                        .mapLeft { it.toServiceError() }
                        .bind()
                }
                .first()
        }
    }

    private suspend fun createReplacementShift(
        subject: RfbpaPrincipal.Subject,
        shift: Shift
    ): Either<WeekPlanServiceError, Shift> = either {
        val replacementShift = salarySystem.createShift(subject, shift.start, shift.end)
            .mapLeft { it.toServiceError() }
            .bind()

        shiftRepository.createOrUpdate(subject, replacementShift)
            .mapLeft { it.toServiceError() }
            .bind()
    }

    private suspend fun reportAndRegisterIllness(
        subject: RfbpaPrincipal.Subject,
        shift: Shift,
        replacementShiftId: ShiftId,
    ): Either<WeekPlanServiceError, Unit> = either {
        val illShift = Shift.create(
            shift.helperBooking,
            shift.shiftId,
            shift.start,
            shift.end,
            shift.registrations + Registration.Illness,
            shift.references + Reference.From(replacementShiftId, Reference.LinkType.ILLNESS),
        )
            .mapLeft { it.toServiceError() }
            .bind()

        salarySystem.reportIllness(subject, shift, replacementShiftId)
            .mapLeft { it.toServiceError() }
            .bind()
        shiftRepository.createOrUpdate(subject, illShift)
            .mapLeft { it.toServiceError() }
            .bind()
    }

    private fun <ErrorType> Raise<ErrorType>.ensureRole(
        principal: RfbpaPrincipal,
        role: RfbpaPrincipal.RfbpaRoles,
        raise: (RfbpaPrincipal, RfbpaPrincipal.RfbpaRoles) -> ErrorType,
    ) {
        ensure(principal.roles.contains(role)) {
            raise(principal, role)
        }
    }

    private fun Shift.ShiftError.toServiceError(): WeekPlanServiceError = when (this) {
        Shift.ShiftError.IllnessReferenceWithoutIllnessRegistration -> TODO()
        Shift.ShiftError.IllnessRegistrationWithoutBooking -> TODO()
        is Shift.ShiftError.StartAfterEnd -> TODO()
    }

    private fun ShiftsError.toServiceError(): WeekPlanServiceError = when (this) {
        ShiftsError.NotAuthorized -> CannotCommunicateWithShiftsRepository
        is ShiftsError.ShiftNotFound -> ShiftMissingInShiftSystem(shiftId)
        is ShiftsError.Unknown -> Unknown(message)
    }

    private fun SalarySystemRepository.RegisterIllnessError.toServiceError(): WeekPlanServiceError = when (this) {
        is SalarySystemRepository.RegisterIllnessError.ShiftNotFound -> ShiftMissingInSalarySystem(
            this.shiftId
        )
    }
}