package dk.rohdef

import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.helper.InMemoryHelperReferences
import dk.rohdef.mithfclient.shift.InMemoryShiftReferences
import dk.rohdef.mithfclient.shift.MithfShiftId
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec
import io.ktor.client.HttpClient

class MithfSalarySystemReferencesTest : FunSpec({
    test("helpers returns an error when credentials are missing") {
        HttpClient().use { http ->
            val system = MithfSalarySystem(
                InMemoryHelperReferences(),
                InMemoryShiftReferences(),
                MithfClient(http, MithfConfiguration("http://localhost")),
            )

            val result = system.helpers(RfbpaPrincipal.Subject("unknown"))
            result shouldBeLeft Unit
        }
    }


    test("shift mapping reuses an existing reference") {
        val shifts = InMemoryShiftReferences()
        val existingId = ShiftId.generateId()
        val existing = MithfShiftId("eid-1")
        shifts.saveShiftReference(existing, existingId)

        HttpClient().use { http ->
            val system = MithfSalarySystem(
                InMemoryHelperReferences(),
                shifts,
                MithfClient(http, MithfConfiguration("http://localhost")),
            )
            val result = system.shiftIdFor(existing)
            result shouldBeRight existingId
        }
    }

    test("shift mapping saves a new reference and reuses it") {
        val shifts = InMemoryShiftReferences()
        val mithfShiftId = MithfShiftId("eid-2")

        HttpClient().use { http ->
            val system = MithfSalarySystem(
                InMemoryHelperReferences(),
                shifts,
                MithfClient(http, MithfConfiguration("http://localhost")),
            )
            val first = system.shiftIdFor(mithfShiftId).shouldBeRight()
            val second = system.shiftIdFor(mithfShiftId)
            val reference = shifts.mithfShiftIdToShiftId(mithfShiftId)

            second shouldBeRight first
            reference shouldBeRight first
        }
    }
})