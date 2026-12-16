package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report

import cl.duoc.teqgastos.data.remote.TeqGastosApiClient
import retrofit2.Response

/**
 * Repositorio para la gestión de rendiciones (Report) y el historial de exportaciones en la base de datos.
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

    fun recordExportBatch(record: ExportRecord, reportIds: List<String>): Boolean {
        return db.recordExportBatch(record, reportIds)
    }

    fun getExportRecords(): List<ExportRecord> {
        return db.getExportRecords()
    }

    fun isReportExported(reportId: String): Boolean {
        return db.isReportExported(reportId)
    }

    fun getExportedReportIds(): Set<String> {
        return db.getExportedReportIds()
    }

    fun confirmExportImported(exportId: String, actor: String): Boolean {
        return db.confirmExportImported(exportId, actor)
    }

    fun logExport(actor: String, count: Int) {
        db.logExport(actor, count)
    }

    suspend fun syncReport(report: Report): Response<Report> {
        return TeqGastosApiClient.api.createReport(report)
    }
}
