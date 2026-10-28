package cl.duoc.teqgastos.model

/**
 * Modelo de datos para un gasto individual.
 */
data class Expense(
    val id: String,
    val reportId: String,
    val owner: String,
    val category: String,
    val amount: Long,
    val currency: String,
    val provider: String,
    val expenseDate: String,
    val paymentMethod: String,
    val receiptPath: String,
    val state: String,
    val syncState: String,
    val sourceKey: String = "",
    val rate: Double,
    val converted: Long,
    val notes: String
)

val categories = listOf(
    "Combustible",
    "Peaje",
    "Estacionamiento",
    "Alimentación",
    "Alojamiento",
    "Insumos",
    "Otros"
)

val paymentMethods = listOf("DINERO_PROPIO", "FONDO_POR_RENDIR", "TARJETA_CORPORATIVA")
