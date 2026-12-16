package cl.duoc.teqgastos.data.remote.dto

data class ReportDecisionRequest(
    val action: String,
    val reason: String?,
    val actor: String
)