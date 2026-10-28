package cl.duoc.teqgastos.model

/**
 * Representa un evento registrado en el sistema de auditoría local.
 */
data class AuditEvent(
    val detail: String,
    val actor: String,
    val time: Long
)
