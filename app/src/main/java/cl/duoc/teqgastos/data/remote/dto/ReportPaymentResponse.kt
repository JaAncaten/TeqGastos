
package cl.duoc.teqgastos.data.remote.dto


import java.math.BigDecimal

data class ReportPaymentResponse(
    val id: String,
    val reportId: String,
    val amount: BigDecimal,
    val reference: String,
    val responsible: String,
    val createdAt: String
)
