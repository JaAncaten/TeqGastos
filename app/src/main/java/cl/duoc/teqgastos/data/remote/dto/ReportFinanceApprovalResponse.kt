
package cl.duoc.teqgastos.data.remote.dto

data class ReportFinanceApprovalResponse(
    val id: String,
    val reportId: String,
    val previousState: String,
    val newState: String,
    val responsible: String,
    val createdAt: String
)
