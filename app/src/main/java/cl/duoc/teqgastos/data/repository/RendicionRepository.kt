package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.Report

/**
 * Repositorio para la gestión de rendiciones (Report) en la base de datos.
 */
class RendicionRepository(private val db: TeqDatabase) {

    fun getReports(owner: String? = null): List<Report> {
        return db.reports(owner)
    }

    fun createReport(owner: String, title: String, center: String): String {
        return db.createReport(owner, title, center)
    }

    fun submit(report: Report) {
        db.submit(report)
    }

    fun demoDeliver(reportId: String) {
        db.demoDeliver(reportId)
    }

    fun decide(report: Report, actor: String, decision: String, reason: String) {
        db.decide(report, actor, decision, reason)
    }

    fun finalApprove(report: Report, actor: String) {
        db.finalApprove(report, actor)
    }

    fun recordPayment(report: Report, actor: String, amount: Long, reference: String) {
        db.recordPayment(report, actor, amount, reference)
    }

    fun isPaid(reportId: String): Boolean {
        return db.paid(reportId)
    }

    fun logExport(actor: String, count: Int) {
        db.logExport(actor, count)
    }
}
