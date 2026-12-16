package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report

import cl.duoc.teqgastos.data.remote.TeqGastosApiClient
import retrofit2.Response


import cl.duoc.teqgastos.data.remote.dto.ReportDecisionRequest
import cl.duoc.teqgastos.data.remote.dto.ReportDecisionResponse

import cl.duoc.teqgastos.data.remote.dto.ReportFinanceApprovalRequest
import cl.duoc.teqgastos.data.remote.dto.ReportFinanceApprovalResponse
import cl.duoc.teqgastos.data.remote.dto.ReportPaymentRequest
import cl.duoc.teqgastos.data.remote.dto.ReportPaymentResponse
import java.math.BigDecimal

/**
 * Repositorio para la gestión de rendiciones (Report) y el historial de exportaciones en la base de datos.
 */
class RendicionRepository(private val db: TeqDatabase) {


    suspend fun submitRemoteFinanceApproval(
        reportId: String,
        responsible: String
    ): Response<ReportFinanceApprovalResponse> {
        val request = ReportFinanceApprovalRequest(
            responsible = responsible
        )

        return TeqGastosApiClient.api.approveReportFinance(
            reportId,
            request
        )
    }

    suspend fun submitRemotePayment(
        reportId: String,
        amount: Long,
        reference: String,
        responsible: String
    ): Response<ReportPaymentResponse> {
        val request = ReportPaymentRequest(
            amount = BigDecimal.valueOf(amount),
            reference = reference,
            responsible = responsible
        )

        return TeqGastosApiClient.api.registerReportPayment(
            reportId,
            request
        )
    }


    fun getReports(owner: String? = null): List<Report> {
        return db.reports(owner)
    }

    fun createReport(owner: String, title: String, center: String): String {
        return db.createReport(owner, title, center)
    }

    fun updateReport(reportId: String, title: String, center: String) {
        db.updateReport(reportId, title, center)
    }

    fun deleteReport(reportId: String, owner: String) {
        db.deleteReport(reportId, owner)
    }

    fun submit(report: Report) {
        db.submit(report)
    }

    fun demoDeliver(reportId: String) {
        db.demoDeliver(reportId)
    }

    fun updateReportState(reportId: String, newState: String) {
        db.updateReportState(reportId, newState)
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
        return TeqGastosApiClient.api.updateReport(
            id = report.id,
            report = report
        )
    }

    suspend fun sendRemoteReport(reportId: String): Response<Report> {
        return TeqGastosApiClient.api.sendReport(reportId)
    }

    suspend fun createRemoteReport(report: Report): Response<Report> {
        return TeqGastosApiClient.api.createReport(report)
    }

    suspend fun getRemoteReportById(id: String): Response<Report> {
        return TeqGastosApiClient.api.getReportById(id)
    }

    suspend fun deleteRemoteReport(reportId: String): Response<Void> {
        return TeqGastosApiClient.api.deleteReport(reportId)
    }

    suspend fun getRemoteReports(): List<Report> {
        return TeqGastosApiClient.api.getReports()
    }

    // Registrar una decisión de Jefatura en el backend
    suspend fun submitRemoteDecision(
        reportId: String,
        action: String,
        reason: String?,
        actor: String
    ): Response<ReportDecisionResponse> {
        val request = ReportDecisionRequest(
            action = action,
            reason = reason,
            actor = actor
        )

        return TeqGastosApiClient.api.submitDecision(
            reportId = reportId,
            request = request
        )
    }

    // Consultar el historial de decisiones en el backend
    suspend fun getRemoteDecisionHistory(
        reportId: String
    ): List<ReportDecisionResponse> {
        return TeqGastosApiClient.api.getDecisionHistory(reportId)
    }
}
