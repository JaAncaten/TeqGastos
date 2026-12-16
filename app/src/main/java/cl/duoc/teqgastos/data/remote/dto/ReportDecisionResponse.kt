package cl.duoc.teqgastos.data.remote.dto

data class ReportDecisionResponse(
    val id: String,
    val reportId: String,
    val action: String,
    val previousState: String,
    val newState: String,
    val reason: String?,
    val actor: String,
    val createdAt: String
)