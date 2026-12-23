package dk.rohdef.rfbpa.web

import arrow.core.Either
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.helperplanning.salary_shifts.SalaryShift
import dk.rohdef.helperplanning.salary_shifts.SalaryWeekPlan
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.helperplanning.shifts.ShiftsError
import dk.rohdef.rfweeks.YearWeek
import dk.rohdef.rfweeks.YearWeekDayAtTime
import io.github.oshai.kotlinlogging.KotlinLogging

class LoggingSalarySystemRepository<Wrapped: SalarySystemRepository<Wrapped, Cred>, Cred: SalarySystemRepository.Credentials<Wrapped>>(
    private val salarySystemRepository: SalarySystemRepository<Wrapped, Cred>,
) : SalarySystemRepository<Wrapped, Cred> by salarySystemRepository {
    private val log = KotlinLogging.logger {}

    override suspend fun bookShift(
        subject: RfbpaPrincipal.Subject,
        shift: SalaryShift,
        helperId: HelperId,
    ): Either<SalarySystemRepository.BookingError, Unit> {
        log.debug { "Booking shift ${shift.shiftId} to helper ${helperId}" }
        return salarySystemRepository.bookShift(subject, shift, helperId)
    }

    override suspend fun unbookShift(
        subject: RfbpaPrincipal.Subject,
        shiftId: ShiftId
    ): Either<SalarySystemRepository.BookingError, Unit> {
        log.debug { "Unbooking shift $shiftId" }
        return salarySystemRepository.unbookShift(subject, shiftId)
    }

    override suspend fun shifts(
        subject: RfbpaPrincipal.Subject,
        yearWeek: YearWeek,
    ): Either<ShiftsError, SalaryWeekPlan> {
        log.debug { "Reading shifts for $yearWeek" }
        return salarySystemRepository.shifts(subject, yearWeek)
    }

    override suspend fun createShift(
        subject: RfbpaPrincipal.Subject,
        start: YearWeekDayAtTime,
        end: YearWeekDayAtTime,
    ): Either<ShiftsError, SalaryShift> {
        log.debug { "Creating shift: ${start.week} ${start.dayOfWeek} ${start.time} -- ${end.time}" }
        val shift = salarySystemRepository.createShift(subject, start, end)

        when (shift) {
            is Either.Right -> log.debug { "Successfully created shift ${shift.value}" }
            is Either.Left -> log.error { "Error creating shift ${shift.value}" }
        }

        return shift
    }
}
