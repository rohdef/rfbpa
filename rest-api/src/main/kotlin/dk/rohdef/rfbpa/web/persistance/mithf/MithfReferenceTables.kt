package dk.rohdef.rfbpa.web.persistance.mithf

import org.jetbrains.exposed.v1.core.Table

object MithfHelperReferenceTable : Table() {
    val helperId = uuid("helper_id")
    val helperNumber = varchar("helper_number", 255).uniqueIndex()
    val mithfHelperId = varchar("vid", 255).nullable().uniqueIndex()

    override val primaryKey = PrimaryKey(helperId)
}

object MithfShiftReferenceTable : Table() {
    val shiftId = uuid("shift_id")
    val mithfShiftId = varchar("eid", 255).uniqueIndex()

    override val primaryKey = PrimaryKey(shiftId)
}