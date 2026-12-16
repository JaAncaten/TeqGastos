
package cl.duoc.teqgastos.data.remote.dto

import java.math.BigDecimal

data class ReportPaymentRequest(
    val amount: BigDecimal,
    val reference: String,
    val responsible: String
)
