package dk.rohdef.mithfclient

import kotlinx.datetime.TimeZone

class Urls(
    val mithf: String,
    private val timeZone: TimeZone,
) {
    val shiftPlan = "$mithf/hf-borger/vagtplan2.php"
    val mitHfAPI = "$mithf/mithf-api.php"
    val shiftApi = "$mithf/vagtplan/vagt-api.php"
}