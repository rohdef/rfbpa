package dk.rohdef.mithfclient

import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.helper.InMemoryHelperReferences
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec

class MithfHelperReferencesTest : FunSpec({
    test("saving an identical helper mapping succeeds") {
        val repository = InMemoryHelperReferences()
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))

        repository.saveHelperReference(mapping) shouldBeRight mapping.helperId
        repository.saveHelperReference(mapping) shouldBeRight mapping.helperId
        repository.helperById(mapping.helperId) shouldBeRight mapping
    }

    test("look up a helper by helper ID") {
        val repository = InMemoryHelperReferences()
        val id = HelperId.generateId()
        val mapping = HelperIdMapping(id, MithfHelperNumber("123"), MithfHelperId("vid-1"))

        repository.helperById(id) shouldBeLeft HelperReferences.FindIdMappingError.HelperIdNotFound(id)
        repository.saveHelperReference(mapping)
        repository.helperById(id) shouldBeRight mapping
    }

    test("look up a helper by helper number") {
        val repository = InMemoryHelperReferences()
        val number = MithfHelperNumber("123")
        val mapping = HelperIdMapping(HelperId.generateId(), number, MithfHelperId("vid-1"))

        repository.helperByNumber(number) shouldBeLeft HelperReferences.FindIdMappingError.HelperNumberNotFound(number)
        repository.saveHelperReference(mapping)
        repository.helperByNumber(number) shouldBeRight mapping
    }

    test("look up a helper by Mithf helper ID") {
        val repository = InMemoryHelperReferences()
        val mithfHelperId = MithfHelperId("vid-1")
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), mithfHelperId)

        repository.helperByMithfHelperId(mithfHelperId) shouldBeLeft
            HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId)
        repository.saveHelperReference(mapping)
        repository.helperByMithfHelperId(mithfHelperId) shouldBeRight mapping
    }

    test("saving an existing helper number with a different helper conflicts") {
        val repository = InMemoryHelperReferences()
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = HelperIdMapping(HelperId.generateId(), mapping.helperNumber, MithfHelperId("vid-2"))

        repository.saveHelperReference(mapping)
        repository.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        repository.helperByNumber(mapping.helperNumber) shouldBeRight mapping
    }

    test("saving an existing Mithf helper ID with a different helper conflicts") {
        val repository = InMemoryHelperReferences()
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("456"), mapping.mithfHelperId)

        repository.saveHelperReference(mapping)
        repository.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        repository.helperByMithfHelperId(mapping.mithfHelperId) shouldBeRight mapping
    }

    test("saving an existing helper ID with a different Mithf helper ID conflicts") {
        val repository = InMemoryHelperReferences()
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = mapping.copy(mithfHelperId = MithfHelperId("vid-2"))

        repository.saveHelperReference(mapping)
        repository.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        repository.helperById(mapping.helperId) shouldBeRight mapping
    }
})