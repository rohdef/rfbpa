package dk.rohdef.helperplanning

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_helper.SalaryHelper
import dk.rohdef.helperplanning.salary_shifts.SalaryWeekPlan
import dk.rohdef.helperplanning.shifts.*
import dk.rohdef.helperplanning.shifts.Shift.Companion.copyUnsafe
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import kotlinx.datetime.DayOfWeek

class MemorySalarySystemRepository : SalarySystemRepository<MemorySalarySystemRepository, MemorySalarySystemRepository.MemorySalarySystemCredentials> {
    fun reset() {
        _shifts.clear()
    }

    override fun registerCredentials(
        subject: RfbpaPrincipal.Subject,
        credentials: MemorySalarySystemCredentials,
    ) {
        // NO-op for in memory, there is no system to authenticate with
    }

    override suspend fun helpers(subject: RfbpaPrincipal.Subject): Either<Unit, List<SalaryHelper>> {
        TODO("Not yet implemented")
    }

    // TODO: 21/09/2024 rohdef - find isolation level - internal doesn't work
    val _shifts =
        mutableMapOf<RfbpaPrincipal.Subject, Map<ShiftId, Shift>>().withDefault { emptyMap() }

    val shifts: Map<ShiftId, Shift>
        get() = _shifts.map { it.value }
            .fold(emptyMap()) { accumulator, value -> accumulator + value }

    override suspend fun bookShift(
        subject: RfbpaPrincipal.Subject,
        shift: Shift,
        helperId: HelperId,
    ): Either<SalarySystemRepository.BookingError, Unit> = either {
        val helperBooking = HelperBooking.Booked(helperId)
        val shiftId = shift.shiftId

        val shift = ensureNotNull(_shifts.getValue(subject)[shiftId]) {
            SalarySystemRepository.BookingError.ShiftNotFound(shiftId)
        }.copyUnsafe(helperBooking = helperBooking)

        _shifts.letValue(subject) { it + (shiftId to shift) }
    }

    override suspend fun reportIllness(
        subject: RfbpaPrincipal.Subject,
        shift: Shift,
        replacementShiftId: ShiftId
    ): Either<SalarySystemRepository.RegisterIllnessError, Unit> = either {
        // TODO we're "forgetting" idempotency
        val shiftId = shift.shiftId
        val shift = ensureNotNull(_shifts.getValue(subject)[shiftId]) {
            SalarySystemRepository.RegisterIllnessError.ShiftNotFound(shiftId)
        }
        val replacementShift = ensureNotNull(_shifts.getValue(subject)[replacementShiftId]) {
            SalarySystemRepository.RegisterIllnessError.ShiftNotFound(replacementShiftId)
        }

        val illShift = shift.copyUnsafe(
            registrations = shift.registrations + Registration.Illness,
            references = shift.references + Reference.From(replacementShiftId, Reference.LinkType.ILLNESS),
        )
        val replacementForIllness = replacementShift.copyUnsafe(
            references = replacementShift.references + Reference.To(shiftId, Reference.LinkType.ILLNESS),
        )

        _shifts.letValue(subject) { it + (shiftId to illShift) }
        _shifts.letValue(subject) { it + (replacementShiftId to replacementForIllness) }
    }

    override suspend fun unbookShift(
        subject: RfbpaPrincipal.Subject,
        shiftId: ShiftId
    ): Either<SalarySystemRepository.BookingError, Unit> = either {
        val helperBooking = HelperBooking.NoBooking

        val shift = ensureNotNull(_shifts.getValue(subject)[shiftId]) {
            SalarySystemRepository.BookingError.ShiftNotFound(shiftId)
        }.copyUnsafe(helperBooking = helperBooking)

        _shifts.letValue(subject) { it + (shiftId to shift) }
    }

    override suspend fun shifts(
        subject: RfbpaPrincipal.Subject,
        yearWeek: YearWeek
    ): Either<ShiftsError, SalaryWeekPlan> = either {
        val shiftsForWeek = _shifts.getValue(subject).values.filter { it.start.yearWeek == yearWeek }
        SalaryWeekPlan(
            yearWeek,
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.MONDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.TUESDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.WEDNESDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.THURSDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.FRIDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.SATURDAY },
            shiftsForWeek.filter { it.start.dayOfWeek == DayOfWeek.SUNDAY },
        )
    }

    override suspend fun createShift(
        subject: RfbpaPrincipal.Subject,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime,
    ): Either<ShiftsError, Shift> = either {
        _shifts[subject] = _shifts.getValue(subject)
        Shift.create(
            HelperBooking.NoBooking,
            ShiftId.generateId(),
            start,
            end,
            listOf(),
            listOf(),
        )
            .mapLeft { TODO() }
            .onRight { shift ->
                _shifts.letValue(subject) { it + (shift.shiftId to shift)}
            }
            .bind()
    }

    object MemorySalarySystemCredentials : SalarySystemRepository.Credentials<MemorySalarySystemRepository>
}
