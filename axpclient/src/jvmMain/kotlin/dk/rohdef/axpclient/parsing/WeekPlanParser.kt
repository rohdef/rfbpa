package dk.rohdef.axpclient.parsing

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import dk.rohdef.axpclient.AxpBookingId
import dk.rohdef.axpclient.helper.AxpIllnessBooking
import dk.rohdef.axpclient.helper.HelperNumber
import dk.rohdef.axpclient.shift.AxpIllnessShift
import dk.rohdef.axpclient.shift.AxpShift
import dk.rohdef.axpclient.shift.WeekPlan
import dk.rohdef.axpclient.shift.Weekday

internal class WeekPlanParser {
    private val shiftParser = ShiftParser()

    suspend fun parse(body: String, helperBooking: suspend (AxpBookingId) -> AxpIllnessBooking): WeekPlan {
        val shiftTable = Ksoup.parse(body)
            .body()
            .select("#mstatus .prettygrey")
            .get(0)

        return WeekPlan(
            weekday(shiftTable, WeekdayTable.Monday, helperBooking),
            weekday(shiftTable, WeekdayTable.Tuesday, helperBooking),
            weekday(shiftTable, WeekdayTable.Wednesday, helperBooking),
            weekday(shiftTable, WeekdayTable.Thursday, helperBooking),
            weekday(shiftTable, WeekdayTable.Friday, helperBooking),
            weekday(shiftTable, WeekdayTable.Saturday, helperBooking),
            weekday(shiftTable, WeekdayTable.Sunday, helperBooking),
        )
    }

    suspend fun weekday(shiftTable: Element, weekday: WeekdayTable, helperBooking: suspend (AxpBookingId) -> AxpIllnessBooking): Weekday {
        val day = shiftTable
            .shiftData(ShiftsField.Day, weekday)
        val evening = shiftTable
            .shiftData(ShiftsField.Evening, weekday)
        val night = shiftTable
            .shiftData(ShiftsField.Night, weekday)
        val allDay = shiftTable
            .shiftData(ShiftsField.AllDay, weekday)
        val long = shiftTable
            .shiftData(ShiftsField.Long, weekday)
        // TODO illness needs to be treated differently, for instance illness does not have a booking id it seems
        val illness = shiftTable
            .illnessData(ShiftsField.Illness, weekday, helperBooking)

        return Weekday(
            day,
            evening,
            night,
            allDay,
            long,
            illness,
        )
    }

    fun illnessBooking(body: String): AxpIllnessBooking {
        val checkedCheckbox = Ksoup.parse(body)
            .body()
            .select(".citizen_search_result_container input[type=\"checkbox\"]")
            .first { it.hasAttr("checked") }

        val helperNumber = checkedCheckbox.bookinData()

        return when(helperNumber) {
            "92505" -> AxpIllnessBooking.VacancyBooking
            "92580" -> AxpIllnessBooking.VacancyBooking
            else -> AxpIllnessBooking.PermanentHelper(HelperNumber(helperNumber))
        }
    }

    private fun Element.bookinData(): String =
        this.value()
            .trim()
            .let {
                if (it.isBlank()) throw IllegalArgumentException("Helper Number cannot be blank")
                else it
            }

    private fun Element.shiftData(shiftsField: ShiftsField, weekday: WeekdayTable): List<AxpShift> =
        this
            .select("tr:eq(${shiftsField.index}) > td:eq(${weekday.index})")
            .first()
            ?.children()
            ?.let { it.map { element -> shiftParser.parseShift(element) } }
            ?: throw IllegalStateException("Missing element for $weekday -> $shiftsField")

    private suspend fun Element.illnessData(shiftsField: ShiftsField, weekday: WeekdayTable, helperBooking: suspend (AxpBookingId) -> AxpIllnessBooking): List<AxpIllnessShift> =
        this
            .select("tr:eq(${shiftsField.index}) > td:eq(${weekday.index})")
            .first()
            ?.children()
            ?.let { it.map { element -> shiftParser.pill(element, helperBooking) } }
            ?: throw IllegalStateException("Missing element for $weekday -> $shiftsField")
}
