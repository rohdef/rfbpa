package dk.rohdef.mithfclient

import dk.rohdef.helperplanning.shifts.ShiftId
import dk.rohdef.mithfclient.shift.InMemoryShiftReferences
import dk.rohdef.mithfclient.shift.MithfShiftId
import dk.rohdef.mithfclient.shift.ShiftReferences
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec

class MithfShiftReferencesTest : FunSpec({
    test("saving an identical shift mapping succeeds") {
        val repository = InMemoryShiftReferences()
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("eid-1")

        repository.saveShiftReference(mithfShiftId, id) shouldBeRight Unit
        repository.saveShiftReference(mithfShiftId, id) shouldBeRight Unit
        repository.mithfShiftIdToShiftId(mithfShiftId) shouldBeRight id
    }

    test("look up a shift by Mithf shift ID") {
        val repository = InMemoryShiftReferences()
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("eid-1")

        repository.mithfShiftIdToShiftId(mithfShiftId) shouldBeLeft ShiftReferences.ShiftIdNotFound(mithfShiftId)
        repository.saveShiftReference(mithfShiftId, id)
        repository.mithfShiftIdToShiftId(mithfShiftId) shouldBeRight id
    }

    test("look up a Mithf shift ID by shift ID") {
        val repository = InMemoryShiftReferences()
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("eid-1")

        repository.shiftIdToMithfShiftId(id) shouldBeLeft ShiftReferences.MithfShiftIdNotFound(id)
        repository.saveShiftReference(mithfShiftId, id)
        repository.shiftIdToMithfShiftId(id) shouldBeRight mithfShiftId
    }

    test("saving an existing Mithf shift ID with a different shift ID conflicts") {
        val repository = InMemoryShiftReferences()
        val mithfShiftId = MithfShiftId("eid-1")
        val id = ShiftId.generateId()
        val otherId = ShiftId.generateId()

        repository.saveShiftReference(mithfShiftId, id)
        repository.saveShiftReference(mithfShiftId, otherId) shouldBeLeft
            ShiftReferences.SaveShiftReferenceError.Conflict(mithfShiftId, otherId)
        repository.mithfShiftIdToShiftId(mithfShiftId) shouldBeRight id
    }

    test("saving an existing shift ID with a different Mithf shift ID conflicts") {
        val repository = InMemoryShiftReferences()
        val id = ShiftId.generateId()
        val mithfShiftId = MithfShiftId("eid-1")
        val otherMithfShiftId = MithfShiftId("eid-2")

        repository.saveShiftReference(mithfShiftId, id)
        repository.saveShiftReference(otherMithfShiftId, id) shouldBeLeft
            ShiftReferences.SaveShiftReferenceError.Conflict(otherMithfShiftId, id)
        repository.shiftIdToMithfShiftId(id) shouldBeRight mithfShiftId
    }
})