package dk.rohdef.mithfclient.helper

import dk.rohdef.helperplanning.helpers.HelperId

data class HelperIdMapping(
    val helperId: HelperId,
    val helperNumber: MithfHelperNumber,
    val mithfHelperId: MithfHelperId,
)