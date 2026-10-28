package cl.duoc.teqgastos.model

/**
 * Modelo de datos para una rendición de gastos.
 */
data class Report(
    val id: String,
    val owner: String,
    val description: String,
    val center: String,
    val state: String,
    val createdAt: Long
)
