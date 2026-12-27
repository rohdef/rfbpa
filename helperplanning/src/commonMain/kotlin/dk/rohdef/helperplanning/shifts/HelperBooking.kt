package dk.rohdef.helperplanning.shifts

import dk.rohdef.helperplanning.helpers.HelperId

sealed interface HelperBooking {
    object NoBooking : HelperBooking {
        override fun toString(): String = "NoBooking"
    }

    object Vacancy : HelperBooking {
        override fun toString(): String = "Vacancy"
    }

    @JvmInline
    value class Booked(val helper: HelperId) : HelperBooking
}