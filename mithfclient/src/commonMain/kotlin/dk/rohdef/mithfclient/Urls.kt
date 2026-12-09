package dk.rohdef.mithfclient

import kotlinx.datetime.TimeZone

class Urls(
    val mithf: String,
    private val timeZone: TimeZone,
) {
    val shiftPlan = "$mithf/vagtplan/index.php"
    val mitHfAPI = "$mithf/mithf-api.php"
    val shiftApi = "$mithf/vagtplan/vagt-api.php"
}