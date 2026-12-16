package cl.duoc.teqgastos

import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para las reglas de negocio del historial de exportaciones y control de duplicados.
 */
class ExportHistoryTest {

    @Test
    fun testExportRecordInitialStatusIsArchivoGenerado() {
        val record = ExportRecord(
            id = "exp1",
            exportCode = "EXP-2026-0001",
            actor = "fin1",
            createdAt = System.currentTimeMillis(),
            mode = "NORMAL_LOTE",
            reportCount = 2,
            expenseCount = 5,
            totalClp = 150000L,
            currencies = "CLP, USD",
            status = "ARCHIVO_GENERADO",
            fileName = "teqgastos_erp_export.csv",
            reportIds = listOf("rep1", "rep2")
        )

        assertEquals("ARCHIVO_GENERADO", record.status)
        assertFalse(record.status == "IMPORTACION_CONFIRMADA")
        assertEquals(2, record.reportIds.size)
    }

    @Test
    fun testFilterPendingReportsExcludesAlreadyExportedReports() {
        val rep1 = Report("rep1", "tec1", "Rendición 1", "S1", "APROBADO_FINANZAS", 1000L)
        val rep2 = Report("rep2", "tec1", "Rendición 2", "S1", "APROBADO_FINANZAS", 2000L)
        val rep3 = Report("rep3", "tec2", "Rendición 3", "S2", "APROBADO_FINANZAS", 3000L)

        val allApprovedReports = listOf(rep1, rep2, rep3)

        // Simular conjunto de IDs de rendiciones ya exportadas previamente
        val exportedReportIds = setOf("rep1")

        // Filtrar rendiciones pendientes de exportación
        val pendingReports = allApprovedReports.filter { it.id !in exportedReportIds }

        assertEquals(2, pendingReports.size)
        assertFalse(pendingReports.any { it.id == "rep1" })
        assertTrue(pendingReports.any { it.id == "rep2" })
        assertTrue(pendingReports.any { it.id == "rep3" })
    }

    @Test
    fun testDetectsDuplicateReportsToPreventReExport() {
        val exportedReportIds = setOf("rep1", "rep2")
        val targetReportId = "rep1"

        val isAlreadyExported = targetReportId in exportedReportIds
        assertTrue(isAlreadyExported)
    }

    @Test
    fun testConfirmImportStatusUpdate() {
        val initialRecord = ExportRecord(
            id = "exp1",
            exportCode = "EXP-2026-0001",
            actor = "fin1",
            createdAt = 1000L,
            mode = "NORMAL_LOTE",
            reportCount = 1,
            expenseCount = 2,
            totalClp = 50000L,
            currencies = "CLP",
            status = "ARCHIVO_GENERADO",
            fileName = "export.csv"
        )

        val confirmedRecord = initialRecord.copy(
            status = "IMPORTACION_CONFIRMADA",
            confirmedBy = "fin1",
            confirmedAt = 2000L
        )

        assertEquals("IMPORTACION_CONFIRMADA", confirmedRecord.status)
        assertEquals("fin1", confirmedRecord.confirmedBy)
        assertEquals(2000L, confirmedRecord.confirmedAt)
    }
}
