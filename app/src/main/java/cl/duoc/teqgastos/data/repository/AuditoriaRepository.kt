package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.AuditEvent

/**
 * Repositorio para consultar los eventos de auditoría registrados.
 */
class AuditoriaRepository(private val db: TeqDatabase) {

    fun getAuditEvents(): List<AuditEvent> {
        return db.auditEvents()
    }
}
