package cl.duoc.teqgastos.model

import java.math.BigDecimal

/**
 * Representa una tasa o indicador económico oficial para la conversión monetaria en informes.
 */
data class EconomicRate(
    val code: String,        // USD, UF, EUR
    val date: String,        // AAAA-MM-DD
    val value: BigDecimal,   // Valor oficial en CLP por unidad (ej. 950.25)
    val source: String = "mindicador.cl",
    val fetchedAt: Long = System.currentTimeMillis()
)
