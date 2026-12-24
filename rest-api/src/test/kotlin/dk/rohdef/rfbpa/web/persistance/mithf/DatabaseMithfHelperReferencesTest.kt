package dk.rohdef.rfbpa.web.persistance.mithf

import dk.rohdef.helperplanning.helpers.HelperId
import dk.rohdef.mithfclient.helper.HelperIdMapping
import dk.rohdef.mithfclient.helper.MithfHelperId
import dk.rohdef.mithfclient.helper.MithfHelperNumber
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.rfbpa.web.persistance.TestDatabaseConnection
import io.kotest.assertions.arrow.core.shouldBeLeft
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec

class DatabaseMithfHelperReferencesTest : FunSpec({
    val helpers = DatabaseMithfHelperReferences()
    TestDatabaseConnection.connect()
    beforeEach { TestDatabaseConnection.init() }

    test("helper references can be looked up by helper id") {
        val id = HelperId.generateId()
        val mapping = HelperIdMapping(id, MithfHelperNumber("123"), MithfHelperId("vid-1"))

        helpers.helperById(id) shouldBeLeft HelperReferences.FindIdMappingError.HelperIdNotFound(id)
        helpers.saveHelperReference(mapping) shouldBeRight id
        helpers.helperById(id) shouldBeRight mapping
    }

    test("helper references can be looked up by helper number") {
        val number = MithfHelperNumber("123")
        val mapping = HelperIdMapping(HelperId.generateId(), number, MithfHelperId("vid-1"))

        helpers.helperByNumber(number) shouldBeLeft HelperReferences.FindIdMappingError.HelperNumberNotFound(number)
        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.helperByNumber(number) shouldBeRight mapping
    }

    test("helper references can be looked up by Mithf helper id") {
        val mithfHelperId = MithfHelperId("vid-1")
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), mithfHelperId)

        helpers.helperByMithfHelperId(mithfHelperId) shouldBeLeft
            HelperReferences.FindIdMappingError.HelperMithfHelperIdNotFound(mithfHelperId)
        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.helperByMithfHelperId(mithfHelperId) shouldBeRight mapping
    }

    test("saving helper references rejects conflicting helper numbers") {
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = HelperIdMapping(HelperId.generateId(), mapping.helperNumber, MithfHelperId("vid-2"))

        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        helpers.helperByNumber(mapping.helperNumber) shouldBeRight mapping
    }

    test("saving helper references rejects conflicting Mithf helper ids") {
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("456"), mapping.mithfHelperId)

        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        helpers.helperByMithfHelperId(mapping.mithfHelperId) shouldBeRight mapping
    }

    test("saving helper references rejects changing an existing Mithf helper id") {
        val mapping = HelperIdMapping(HelperId.generateId(), MithfHelperNumber("123"), MithfHelperId("vid-1"))
        val conflict = mapping.copy(mithfHelperId = MithfHelperId("vid-2"))

        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.saveHelperReference(mapping) shouldBeRight mapping.helperId
        helpers.saveHelperReference(conflict) shouldBeLeft HelperReferences.SaveHelperReferenceError.Conflict(conflict)
        helpers.helperById(mapping.helperId) shouldBeRight mapping
    }

})