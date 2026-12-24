package dk.rohdef.rfbpa.web.persistance.mithf

import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.rfbpa.web.persistance.TestDatabaseConnection
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec

class DatabaseMithfShiftReferencesTest : FunSpec({
    val shifts = DatabaseMithfShiftReferences()
    TestDatabaseConnection.connect()
    beforeEach { TestDatabaseConnection.init() }

    test("shift references can be looked up by Mithf shift id") {
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("123")

        shifts.mithfShiftIdToShiftId(mithfShiftId) shouldBeLeft ShiftReferences.ShiftIdNotFound(mithfShiftId)
        shifts.saveShiftReference(mithfShiftId, id) shouldBeRight Unit
        shifts.mithfShiftIdToShiftId(mithfShiftId) shouldBeRight id
    }

    test("shift references can be looked up by shift id") {
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("123")

        shifts.shiftIdToMithfShiftId(id) shouldBeLeft ShiftReferences.MithfShiftIdNotFound(id)
        shifts.saveShiftReference(mithfShiftId, id) shouldBeRight Unit
        shifts.shiftIdToMithfShiftId(id) shouldBeRight mithfShiftId
    }

    test("saving shift references rejects conflicting identifiers") {
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("123")
        val otherId = ShiftId.generateId()
        val otherMithfShiftId = MithfShiftId("456")

        shifts.saveShiftReference(mithfShiftId, id) shouldBeRight Unit
        shifts.saveShiftReference(mithfShiftId, id) shouldBeRight Unit

        shifts.saveShiftReference(mithfShiftId, otherId) shouldBeLeft
            ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, otherId)
        shifts.saveShiftReference(otherMithfShiftId, id) shouldBeLeft
            ShiftReferences.SaveShiftReferenceError.Conflict(otherMithfShiftId, id)

        shifts.mithfShiftIdToShiftId(mithfShiftId) shouldBeRight id
        shifts.shiftIdToMithfShiftId(id) shouldBeRight mithfShiftId
    }
})