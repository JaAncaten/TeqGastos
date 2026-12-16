package cl.duoc.teqgastos

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.AuthResult
import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.User
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/**
 * Pruebas de integración para TeqDatabase.kt utilizando Robolectric y SQLite real.
 * Comprueba operaciones CRUD, restricciones de unicidad, transacciones, topes y migraciones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TeqDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: TeqDatabase

    private val tecnicoUser = User("tec1", "Técnico A", "tecnico1@teqgastos.cl", "TECNICO")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TeqDatabase.DATABASE_NAME)
        db = TeqDatabase(context)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TeqDatabase.DATABASE_NAME)
    }

    // =========================================================================
    // A. USUARIOS
    // =========================================================================

    @Test
    fun testSeedUsersCreatesDemoAccounts() {
        val user1 = db.getUserById("tec1")
        val user2 = db.getUserById("jef1")
        val user3 = db.getUserById("fin1")

        assertNotNull(user1)
        assertNotNull(user2)
        assertNotNull(user3)
        assertEquals("tecnico1@teqgastos.cl", user1?.email)
        assertEquals("TECNICO", user1?.rol)
        assertEquals("JEFATURA", user2?.rol)
        assertEquals("FINANZAS", user3?.rol)
    }

    @Test
    fun testGetUserByIdFoundAndNotFound() {
        val found = db.getUserById("tec2")
        val notFound = db.getUserById("unknown_id")

        assertNotNull(found)
        assertEquals("tecnico2@teqgastos.cl", found?.email)
        assertNull(notFound)
    }

    @Test
    fun testAuthenticateUserSuccess() {
        val result = db.authenticateUser("tecnico1@teqgastos.cl", "Tecnico123!")

        assertTrue(result is AuthResult.Success)
        val user = (result as AuthResult.Success).user
        assertEquals("tec1", user.id)
        assertEquals("TECNICO", user.rol)
    }

    @Test
    fun testAuthenticateUserFailureWrongPasswordOrEmail() {
        val wrongPass = db.authenticateUser("tecnico1@teqgastos.cl", "WrongPass123!")
        val wrongEmail = db.authenticateUser("desconocido@teqgastos.cl", "Tecnico123!")

        assertTrue(wrongPass is AuthResult.Error)
        assertTrue(wrongEmail is AuthResult.Error)
        assertEquals("Credenciales incorrectas", (wrongPass as AuthResult.Error).message)
        assertEquals("Credenciales incorrectas", (wrongEmail as AuthResult.Error).message)
    }

    @Test
    fun testAuthenticateUserFailureInactiveAccount() {
        // Desactivar cuenta en SQLite
        val cv = ContentValues().apply { put("activo", 0) }
        db.writableDatabase.update("users", cv, "id = ?", arrayOf("tec1"))

        val result = db.authenticateUser("tecnico1@teqgastos.cl", "Tecnico123!")

        assertTrue(result is AuthResult.Error)
        assertEquals("La cuenta se encuentra inactiva", (result as AuthResult.Error).message)
    }

    // =========================================================================
    // B. RENDICIONES
    // =========================================================================

    @Test
    fun testCreateAndQueryReports() {
        val reportId = db.createReport("tec1", "Rendición Antofagasta", "S1")

        assertNotNull(reportId)
        val allReports = db.reports(null)
        val tec1Reports = db.reports("tec1")
        val tec2Reports = db.reports("tec2")

        assertTrue(allReports.any { it.id == reportId })
        assertTrue(tec1Reports.any { it.id == reportId })
        assertFalse(tec2Reports.any { it.id == reportId })
    }

    @Test
    fun testReportStateTransitionsAndDecisionConstraints() {
        val repId = db.createReport("tec1", "Rendición Flujo", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        // Agregar gasto con comprobante obligatorio
        db.addExpense(rep, "Combustible", 30000L, "CLP", "Copec", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "Notas")

        // 1. Enviar a revisión (BORRADOR -> ENVIO_PENDIENTE)
        db.submit(rep)
        var updated = db.reports("tec1").first { it.id == repId }
        assertEquals("ENVIO_PENDIENTE", updated.state)

        // 2. Simular recepción en servidor (ENVIO_PENDIENTE -> PENDIENTE_JEFATURA)
        db.demoDeliver(repId)
        updated = db.reports("tec1").first { it.id == repId }
        assertEquals("PENDIENTE_JEFATURA", updated.state)

        // 3. Decisión Jefatura (PENDIENTE_JEFATURA -> APROBADO_JEFATURA)
        db.decide(updated, "jef1", "APROBADO_JEFATURA", "")
        updated = db.reports("tec1").first { it.id == repId }
        assertEquals("APROBADO_JEFATURA", updated.state)

        // 4. Aprobación Final Finanzas (APROBADO_JEFATURA -> APROBADO_FINANZAS)
        db.finalApprove(updated, "fin1")
        updated = db.reports("tec1").first { it.id == repId }
        assertEquals("APROBADO_FINANZAS", updated.state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testSubmitFailsWhenReportHasNoExpenses() {
        val repId = db.createReport("tec1", "Rendición Vacía", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        db.submit(rep)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testDecideFailsWithoutReasonOnObservation() {
        val repId = db.createReport("tec1", "Rendición Test", "S1")
        val rep = db.reports("tec1").first { it.id == repId }
        db.addExpense(rep, "Peaje", 5000L, "CLP", "Autopista", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "")
        db.submit(rep)
        db.demoDeliver(repId)
        val pendingRep = db.reports("tec1").first { it.id == repId }

        // Debe lanzar excepción al observar sin motivo
        db.decide(pendingRep, "jef1", "OBSERVADO", "")
    }

    // =========================================================================
    // C. GASTOS
    // =========================================================================

    @Test
    fun testAddGetUpdateDeleteExpense() {
        val repId = db.createReport("tec1", "Rendición Gastos", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        val expId = db.addExpense(rep, "Alimentación", 20000L, "CLP", "Restorán", "2025-02-28", "DINERO_PROPIO", "receipt1.jpg", "Almuerzo")

        val exp = db.getExpenseById(expId)
        assertNotNull(exp)
        assertEquals("Alimentación", exp?.category)
        assertEquals(20000L, exp?.amount)

        // Actualizar gasto
        db.updateExpense(rep, expId, "Alimentación", 25000L, "CLP", "Restorán Editado", "2025-02-28", "DINERO_PROPIO", "receipt1.jpg", "Editado", 1.0, "tec1")
        val updatedExp = db.getExpenseById(expId)
        assertEquals(25000L, updatedExp?.amount)
        assertEquals("Restorán Editado", updatedExp?.provider)

        // Actualizar comprobante
        db.updateExpenseReceipt(rep, expId, "receipt2.jpg", "tec1")
        assertEquals("receipt2.jpg", db.getExpenseById(expId)?.receiptPath)

        // Eliminar gasto
        db.deleteExpense(rep, expId, "tec1")
        assertNull(db.getExpenseById(expId))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testAddExpenseEnforcesCategoryCap() {
        val repId = db.createReport("tec1", "Rendición Tope Excedido", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        // Alimentación tope es $40.000 CLP. Intentar agregar $40.001 debe fallar
        db.addExpense(rep, "Alimentación", 40001L, "CLP", "Restaurant", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "")
    }

    @Test(expected = IllegalArgumentException::class)
    fun testAddExpenseRejectsDuplicateSourceKey() {
        val repId = db.createReport("tec1", "Rendición TeqRuta", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        db.addExpense(rep, "Peaje", 5000L, "CLP", "Autopista", "2025-02-28", "DINERO_PROPIO", "rcpt1.jpg", "", 1.0, "TEQRUTA:101")
        // Segunda inserción con la misma clave de origen debe fallar por UNIQUE constraint
        db.addExpense(rep, "Peaje", 5000L, "CLP", "Autopista", "2025-02-28", "DINERO_PROPIO", "rcpt2.jpg", "", 1.0, "TEQRUTA:101")
    }

    @Test(expected = IllegalArgumentException::class)
    fun testAddExpenseRejectsDuplicateReceiptPath() {
        val repId = db.createReport("tec1", "Rendición Foto Duplicada", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        db.addExpense(rep, "Estacionamiento", 3000L, "CLP", "Mall", "2025-02-28", "DINERO_PROPIO", "misma_foto.jpg", "")
        db.addExpense(rep, "Otros", 4000L, "CLP", "Librería", "2025-02-28", "DINERO_PROPIO", "misma_foto.jpg", "")
    }

    // =========================================================================
    // D. PAGOS
    // =========================================================================

    @Test
    fun testRecordPaymentAndIsPaidSuccess() {
        val repId = db.createReport("tec1", "Rendición Pagada", "S1")
        val rep = db.reports("tec1").first { it.id == repId }
        db.addExpense(rep, "Combustible", 20000L, "CLP", "Shell", "2025-02-28", "DINERO_PROPIO", "rcpt.jpg", "")
        db.submit(rep)
        db.demoDeliver(repId)
        val pendingRep = db.reports("tec1").first { it.id == repId }
        db.decide(pendingRep, "jef1", "APROBADO_JEFATURA", "")
        val jefRep = db.reports("tec1").first { it.id == repId }
        db.finalApprove(jefRep, "fin1")
        val approvedRep = db.reports("tec1").first { it.id == repId }

        assertFalse(db.paid(repId))

        db.recordPayment(approvedRep, "fin1", 20000L, "TRANSFERENCIA-001")

        assertTrue(db.paid(repId))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testRecordPaymentFailsWhenNotApprovedByFinanzas() {
        val repId = db.createReport("tec1", "Rendición No Aprobada", "S1")
        val rep = db.reports("tec1").first { it.id == repId }

        // Debe fallar porque está en estado BORRADOR
        db.recordPayment(rep, "fin1", 10000L, "TR-002")
    }

    // =========================================================================
    // E. TARIFAS ECONÓMICAS
    // =========================================================================

    @Test
    fun testSaveAndGetEconomicRates() {
        val rateUsd = EconomicRate("USD", "2025-02-28", BigDecimal("950.25"), "mindicador.cl")
        val rateUfOld = EconomicRate("UF", "2025-02-20", BigDecimal("38100.00"), "mindicador.cl")
        val rateUfNew = EconomicRate("UF", "2025-02-25", BigDecimal("38200.50"), "mindicador.cl")

        db.saveEconomicRate(rateUsd)
        db.saveEconomicRate(rateUfOld)
        db.saveEconomicRate(rateUfNew)

        val exactUsd = db.getEconomicRate("USD", "2025-02-28")
        assertNotNull(exactUsd)
        assertEquals(BigDecimal("950.25"), exactUsd?.value)

        val latestUf = db.getLatestEconomicRate("UF", "2025-02-28")
        assertNotNull(latestUf)
        assertEquals("2025-02-25", latestUf?.date)
        assertEquals(BigDecimal("38200.50"), latestUf?.value)
    }

    @Test
    fun testSaveEconomicRateReplacesDuplicateKey() {
        val rate1 = EconomicRate("EUR", "2025-02-28", BigDecimal("1000.00"), "Fuente 1")
        val rate2 = EconomicRate("EUR", "2025-02-28", BigDecimal("1020.50"), "Fuente 2")

        db.saveEconomicRate(rate1)
        db.saveEconomicRate(rate2)

        val currentRate = db.getEconomicRate("EUR", "2025-02-28")
        assertEquals(BigDecimal("1020.50"), currentRate?.value)
        assertEquals("Fuente 2", currentRate?.source)
    }

    // =========================================================================
    // F. EXPORTACIONES ERP
    // =========================================================================

    @Test
    fun testRecordExportBatchAndConfirmImported() {
        val repId = db.createReport("tec1", "Rendición Exportar", "S1")
        val record = ExportRecord("exp_test1", "EXP-2026-0001", "fin1", 1000L, "NORMAL_LOTE", 1, 1, 30000L, "CLP", "ARCHIVO_GENERADO", "export.csv")

        val success = db.recordExportBatch(record, listOf(repId))
        assertTrue(success)

        assertTrue(db.isReportExported(repId))
        assertTrue(db.getExportedReportIds().contains(repId))

        val records = db.getExportRecords()
        assertEquals(1, records.size)
        assertEquals("EXP-2026-0001", records[0].exportCode)

        val confirmed = db.confirmExportImported("exp_test1", "fin1")
        assertTrue(confirmed)
        val updatedRecord = db.getExportRecords().first { it.id == "exp_test1" }
        assertEquals("IMPORTACION_CONFIRMADA", updatedRecord.status)
        assertEquals("fin1", updatedRecord.confirmedBy)
    }

    @Test
    fun testRecordExportBatchRollsBackOnDuplicateReportId() {
        val repId = db.createReport("tec1", "Rendición Duplicada ERP", "S1")
        val record1 = ExportRecord("exp1", "EXP-2026-0001", "fin1", 1000L, "NORMAL_LOTE", 1, 1, 10000L, "CLP", "ARCHIVO_GENERADO", "csv1.csv")
        val record2 = ExportRecord("exp2", "EXP-2026-0002", "fin1", 2000L, "NORMAL_LOTE", 1, 1, 10000L, "CLP", "ARCHIVO_GENERADO", "csv2.csv")

        assertTrue(db.recordExportBatch(record1, listOf(repId)))

        // Intentar registrar segundo lote con la misma rendición debe retornar false por restricción UNIQUE
        val result = db.recordExportBatch(record2, listOf(repId))
        assertFalse(result)

        // Verificar que el segundo lote NO se registró en la tabla 'exports'
        val exports = db.getExportRecords()
        assertEquals(1, exports.size)
        assertEquals("EXP-2026-0001", exports[0].exportCode)
    }

    // =========================================================================
    // G. AUDITORÍA
    // =========================================================================

    @Test
    fun testAuditAndAuditEvents() {
        db.audit("tec1", "Prueba auditoría evento 1")
        db.audit("jef1", "Prueba auditoría evento 2")

        val events = db.auditEvents()

        assertTrue(events.size >= 2)
        assertTrue(events.any { it.detail == "Prueba auditoría evento 1" && it.actor == "tec1" })
        assertTrue(events.any { it.detail == "Prueba auditoría evento 2" && it.actor == "jef1" })
    }

    // =========================================================================
    // H. MIGRACIONES (v3 -> v4)
    // =========================================================================

    @Test
    fun testMigrationV3ToV4PreservesLegacyDataAndCreatesV4Schema() {
        val migrationDbPath = context.getDatabasePath("test_migration_v3.db")
        context.deleteDatabase("test_migration_v3.db")

        val rawDb = SQLiteDatabase.openOrCreateDatabase(migrationDbPath, null)
        rawDb.version = 3

        // Crear tablas v3
        rawDb.execSQL("CREATE TABLE reports(id TEXT PRIMARY KEY,owner TEXT NOT NULL,description TEXT NOT NULL,center TEXT NOT NULL,state TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE expenses(id TEXT PRIMARY KEY,reportId TEXT NOT NULL,owner TEXT NOT NULL,category TEXT NOT NULL,amount INTEGER NOT NULL,currency TEXT NOT NULL,provider TEXT NOT NULL,expenseDate TEXT NOT NULL,paymentMethod TEXT NOT NULL,receiptPath TEXT NOT NULL,state TEXT NOT NULL,syncState TEXT NOT NULL,sourceKey TEXT UNIQUE,rate REAL NOT NULL,converted INTEGER NOT NULL,notes TEXT NOT NULL)")
        rawDb.execSQL("CREATE TABLE audits(id INTEGER PRIMARY KEY AUTOINCREMENT,detail TEXT NOT NULL,actor TEXT NOT NULL,time INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE payments(id TEXT PRIMARY KEY,reportId TEXT UNIQUE NOT NULL,amount INTEGER NOT NULL,reference TEXT NOT NULL,actor TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        rawDb.execSQL("CREATE TABLE users(id TEXT PRIMARY KEY,nombre TEXT NOT NULL,email TEXT UNIQUE NOT NULL,passwordHash TEXT NOT NULL,salt TEXT NOT NULL,rol TEXT NOT NULL,equipo TEXT NOT NULL,activo INTEGER NOT NULL DEFAULT 1)")
        rawDb.execSQL("CREATE TABLE economic_rates(code TEXT NOT NULL,date TEXT NOT NULL,value TEXT NOT NULL,source TEXT NOT NULL,fetchedAt INTEGER NOT NULL,PRIMARY KEY(code, date))")
        rawDb.execSQL("CREATE TABLE exports(id TEXT PRIMARY KEY,actor TEXT NOT NULL,createdAt INTEGER NOT NULL,reportCount INTEGER NOT NULL)")

        // Insertar registro legacy v3
        rawDb.execSQL("INSERT INTO exports (id, actor, createdAt, reportCount) VALUES ('legacy_001', 'fin1', 1000, 2)")

        // Ejecutar migración v3 -> v4
        db.onUpgrade(rawDb, 3, 4)

        // Verificar esquema v4
        val cursorExports = rawDb.rawQuery("SELECT id, exportCode, actor, status, fileName FROM exports WHERE id = 'legacy_001'", null)
        cursorExports.use {
            assertTrue(it.moveToFirst())
            assertEquals("legacy_001", it.getString(0))
            assertEquals("EXP-LEGACY-legacy_001", it.getString(1))
            assertEquals("fin1", it.getString(2))
            assertEquals("ARCHIVO_GENERADO", it.getString(3))
            assertEquals("exportacion_legacy.csv", it.getString(4))
        }

        // Verificar tabla export_items creada
        val cursorItems = rawDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='export_items'", null)
        cursorItems.use { assertTrue(it.moveToFirst()) }

        rawDb.close()
        context.deleteDatabase("test_migration_v3.db")
    }
}
