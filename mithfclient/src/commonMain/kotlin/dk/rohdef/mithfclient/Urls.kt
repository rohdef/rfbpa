package dk.rohdef.mithfclient

class Urls(
    val mithf: String,
) {
    val shiftPlan = "$mithf/hf-borger/vagtplan2.php"
    val shiftPlanApi = "$mithf/hf-borger/vagtplan2-api.php"
    val mitHfAPI = "$mithf/mithf-api.php"
    val shiftApi = "$mithf/vagtplan/vagt-api.php"
}