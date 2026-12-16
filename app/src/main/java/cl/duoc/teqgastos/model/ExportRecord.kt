package cl.duoc.teqgastos.model

/**
 * Representa un lote de exportación al ERP registrado en el historial.
 */
data class ExportRecord(
    val id: String,
    val exportCode: String,          // ej. EXP-2026-0001
    val actor: String,               // Usuario Finanzas responsable
    val createdAt: Long,             // Timestamp de generación
    val mode: String,                // "NORMAL_LOTE" o "PERSONALIZADA"
    val reportCount: Int,
    val expenseCount: Int,
    val totalClp: Long,
    val currencies: String,          // ej. "CLP, USD, UF"
    val status: String,              // "ARCHIVO_GENERADO" o "IMPORTACION_CONFIRMADA"
    val fileName: String,
    val reportIds: List<String> = emptyList(),
    val confirmedBy: String = "",
    val confirmedAt: Long = 0L
)
