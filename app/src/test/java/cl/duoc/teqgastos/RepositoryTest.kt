package cl.duoc.teqgastos

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.data.remote.EconomicIndicatorApi
import cl.duoc.teqgastos.data.repository.AuditoriaRepository
import cl.duoc.teqgastos.data.repository.EconomicRateRepository
import cl.duoc.teqgastos.data.repository.GastoRepository
import cl.duoc.teqgastos.data.repository.RateResult
import cl.duoc.teqgastos.data.repository.RendicionRepository
import cl.duoc.teqgastos.data.repository.UserRepository
import cl.duoc.teqgastos.model.AuditEvent
import cl.duoc.teqgastos.model.AuthResult
import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.User
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

/**
 * Pruebas unitarias para la capa de Repositorios (UserRepository, RendicionRepository,
 * GastoRepository, EconomicRateRepository y AuditoriaRepository) simulando dependencias con MockK.
 */
class RepositoryTest {

    private lateinit var db: TeqDatabase
    private lateinit var api: EconomicIndicatorApi

    private lateinit var userRepo: UserRepository
    private lateinit var rendicionRepo: RendicionRepository
    private lateinit var gastoRepo: GastoRepository
    private lateinit var rateRepo: EconomicRateRepository
    private lateinit var auditoriaRepo: AuditoriaRepository

    private val sampleUser = User("tec1", "Técnico A", "tecnico1@teqgastos.cl", "TECNICO")
    private val sampleReport = Report("rep1", "tec1", "Rendición Terreno", "S1", "BORRADOR", 1000L)
    private val sampleExpense = Expense(
        id = "exp1", reportId = "rep1", owner = "tec1", category = "Combustible",
        amount = 50000L, currency = "CLP", provider = "Copec", expenseDate = "2025-02-28",
        paymentMethod = "DINERO_PROPIO", receiptPath = "receipt.jpg", state = "BORRADOR",
        syncState = "PENDIENTE", rate = 1.0, converted = 50000L, notes = "Carga"
    )

    @Before
    fun setUp() {
        db = mockk(relaxed = true)
        api = mockk(relaxed = true)

        userRepo = UserRepository(db)
        rendicionRepo = RendicionRepository(db)
        gastoRepo = GastoRepository(db)
        rateRepo = EconomicRateRepository(db, api)
        auditoriaRepo = AuditoriaRepository(db)
    }

    // =========================================================================
    // 1. PRUEBAS DE USER REPOSITORY
    // =========================================================================

    @Test
    fun testUserRepoAuthenticateSuccess() {
        every { db.authenticateUser("tecnico1@teqgastos.cl", "Tecnico123!") } returns AuthResult.Success(sampleUser)

        val result = userRepo.authenticate("tecnico1@teqgastos.cl", "Tecnico123!")

        assertTrue(result is AuthResult.Success)
        assertEquals(sampleUser, (result as AuthResult.Success).user)
        verify(exactly = 1) { db.authenticateUser("tecnico1@teqgastos.cl", "Tecnico123!") }
    }

    @Test
    fun testUserRepoAuthenticateFailure() {
        every { db.authenticateUser("tecnico1@teqgastos.cl", "wrong") } returns AuthResult.Error("Credenciales incorrectas")

        val result = userRepo.authenticate("tecnico1@teqgastos.cl", "wrong")

        assertTrue(result is AuthResult.Error)
        assertEquals("Credenciales incorrectas", (result as AuthResult.Error).message)
    }

    @Test
    fun testUserRepoGetUserByIdFound() {
        every { db.getUserById("tec1") } returns sampleUser

        val user = userRepo.getUserById("tec1")

        assertEquals(sampleUser, user)
    }

    @Test
    fun testUserRepoGetUserByIdNotFound() {
        every { db.getUserById("unknown") } returns null

        val user = userRepo.getUserById("unknown")

        assertNull(user)
    }

    // =========================================================================
    // 2. PRUEBAS DE RENDICION REPOSITORY
    // =========================================================================

    @Test
    fun testRendicionRepoGetReportsDelegatesToDatabase() {
        every { db.reports("tec1") } returns listOf(sampleReport)

        val reports = rendicionRepo.getReports("tec1")

        assertEquals(1, reports.size)
        assertEquals("rep1", reports[0].id)
        verify { db.reports("tec1") }
    }

    @Test
    fun testRendicionRepoCreateReportDelegatesToDatabase() {
        every { db.createReport("tec1", "Rendición Test", "S1") } returns "rep100"

        val reportId = rendicionRepo.createReport("tec1", "Rendición Test", "S1")

        assertEquals("rep100", reportId)
        verify { db.createReport("tec1", "Rendición Test", "S1") }
    }

    @Test
    fun testRendicionRepoSubmitDelegatesToDatabase() {
        rendicionRepo.submit(sampleReport)
        verify { db.submit(sampleReport) }
    }

    @Test
    fun testRendicionRepoDecideDelegatesToDatabase() {
        rendicionRepo.decide(sampleReport, "jef1", "APROBADO_JEFATURA", "")
        verify { db.decide(sampleReport, "jef1", "APROBADO_JEFATURA", "") }
    }

    @Test
    fun testRendicionRepoFinalApproveDelegatesToDatabase() {
        rendicionRepo.finalApprove(sampleReport, "fin1")
        verify { db.finalApprove(sampleReport, "fin1") }
    }

    @Test
    fun testRendicionRepoRecordPaymentAndIsPaid() {
        every { db.paid("rep1") } returns true

        rendicionRepo.recordPayment(sampleReport, "fin1", 50000L, "TR-101")
        val isPaid = rendicionRepo.isPaid("rep1")

        assertTrue(isPaid)
        verify { db.recordPayment(sampleReport, "fin1", 50000L, "TR-101") }
        verify { db.paid("rep1") }
    }

    @Test
    fun testRendicionRepoExportRecordsDelegatesToDatabase() {
        val sampleRecord = ExportRecord("exp1", "EXP-2026-0001", "fin1", 1000L, "NORMAL_LOTE", 1, 2, 50000L, "CLP", "ARCHIVO_GENERADO", "export.csv")
        every { db.recordExportBatch(sampleRecord, listOf("rep1")) } returns true
        every { db.getExportRecords() } returns listOf(sampleRecord)
        every { db.isReportExported("rep1") } returns true
        every { db.confirmExportImported("exp1", "fin1") } returns true

        val recorded = rendicionRepo.recordExportBatch(sampleRecord, listOf("rep1"))
        val history = rendicionRepo.getExportRecords()
        val isExported = rendicionRepo.isReportExported("rep1")
        val confirmed = rendicionRepo.confirmExportImported("exp1", "fin1")

        assertTrue(recorded)
        assertEquals(1, history.size)
        assertTrue(isExported)
        assertTrue(confirmed)

        verify { db.recordExportBatch(sampleRecord, listOf("rep1")) }
        verify { db.getExportRecords() }
        verify { db.isReportExported("rep1") }
        verify { db.confirmExportImported("exp1", "fin1") }
    }

    // =========================================================================
    // 3. PRUEBAS DE GASTO REPOSITORY
    // =========================================================================

    @Test
    fun testGastoRepoGetExpensesAndExpenseById() {
        every { db.expenses("rep1") } returns listOf(sampleExpense)
        every { db.getExpenseById("exp1") } returns sampleExpense

        val expenses = gastoRepo.getExpenses("rep1")
        val expense = gastoRepo.getExpenseById("exp1")

        assertEquals(1, expenses.size)
        assertEquals(sampleExpense, expense)
        verify { db.expenses("rep1") }
        verify { db.getExpenseById("exp1") }
    }

    @Test
    fun testGastoRepoAddUpdateDeleteExpenseDelegatesToDatabase() {
        every {
            db.addExpense(sampleReport, "Combustible", 50000L, "CLP", "Copec", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "Notas")
        } returns "exp1"

        val id = gastoRepo.addExpense(
            report = sampleReport, category = "Combustible", amount = 50000L,
            currency = "CLP", provider = "Copec", date = "2025-02-28", method = "DINERO_PROPIO",
            receipt = "receipt.jpg", notes = "Notas"
        )

        gastoRepo.updateExpense(
            report = sampleReport, expenseId = "exp1", category = "Combustible", amount = 60000L,
            currency = "CLP", provider = "Copec", date = "2025-02-28", method = "DINERO_PROPIO",
            receipt = "receipt.jpg", notes = "Editado", actor = "tec1"
        )

        gastoRepo.deleteExpense(sampleReport, "exp1", "tec1")

        assertEquals("exp1", id)
        verify { db.addExpense(sampleReport, "Combustible", 50000L, "CLP", "Copec", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "Notas") }
        verify { db.updateExpense(sampleReport, "exp1", "Combustible", 60000L, "CLP", "Copec", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "Editado", 1.0, "tec1") }
        verify { db.deleteExpense(sampleReport, "exp1", "tec1") }
    }

    // =========================================================================
    // 4. PRUEBAS DE ECONOMIC RATE REPOSITORY (ESTRATEGIA 6 PASOS)
    // =========================================================================

    @Test
    fun testClpCurrencyReturnsFixedBaseRate() = runTest {
        val result = rateRepo.getRateForCurrencyAndDate("CLP", "2025-02-28")

        assertTrue(result is RateResult.Success)
        val rate = (result as RateResult.Success).rate
        assertEquals("CLP", rate.code)
        assertEquals(BigDecimal.ONE, rate.value)
        verify(exactly = 0) { db.getEconomicRate(any(), any()) }
        coVerify(exactly = 0) { api.fetchRateForDate(any(), any()) }
    }

    @Test
    fun testLocalRateFoundReturnsLocalRate() = runTest {
        val localRate = EconomicRate("USD", "2025-02-28", BigDecimal("950.25"), "SQLite")
        every { db.getEconomicRate("USD", "2025-02-28") } returns localRate

        val result = rateRepo.getRateForCurrencyAndDate("USD", "2025-02-28")

        assertTrue(result is RateResult.Success)
        assertEquals(localRate, (result as RateResult.Success).rate)
        coVerify(exactly = 0) { api.fetchRateForDate(any(), any()) }
    }

    @Test
    fun testRemoteRateFoundSavesToDbAndReturnsRate() = runTest {
        val remoteRate = EconomicRate("USD", "2025-02-28", BigDecimal("950.25"), "mindicador.cl")
        every { db.getEconomicRate("USD", "2025-02-28") } returns null
        coEvery { api.fetchRateForDate("USD", "2025-02-28") } returns remoteRate

        val result = rateRepo.getRateForCurrencyAndDate("USD", "2025-02-28")

        assertTrue(result is RateResult.Success)
        assertEquals(remoteRate, (result as RateResult.Success).rate)
        verify { db.saveEconomicRate(remoteRate) }
    }

    @Test
    fun testFallbackToLatestLocalRateWhenApiFails() = runTest {
        val latestLocalRate = EconomicRate("USD", "2025-02-27", BigDecimal("948.00"), "SQLite Previous")
        every { db.getEconomicRate("USD", "2025-02-28") } returns null
        coEvery { api.fetchRateForDate("USD", "2025-02-28") } returns null
        every { db.getLatestEconomicRate("USD", "2025-02-28") } returns latestLocalRate

        val result = rateRepo.getRateForCurrencyAndDate("USD", "2025-02-28")

        assertTrue(result is RateResult.Success)
        assertEquals(latestLocalRate, (result as RateResult.Success).rate)
    }

    @Test
    fun testFallbackToLatestRemoteRateWhenLocalFails() = runTest {
        val latestRemoteRate = EconomicRate("USD", "2025-02-28", BigDecimal("952.10"), "mindicador.cl")
        every { db.getEconomicRate("USD", "2025-02-28") } returns null
        coEvery { api.fetchRateForDate("USD", "2025-02-28") } returns null
        every { db.getLatestEconomicRate("USD", "2025-02-28") } returns null
        coEvery { api.fetchLatestRates() } returns mapOf("USD" to latestRemoteRate)

        val result = rateRepo.getRateForCurrencyAndDate("USD", "2025-02-28")

        assertTrue(result is RateResult.Success)
        assertEquals(latestRemoteRate, (result as RateResult.Success).rate)
        verify { db.saveEconomicRate(latestRemoteRate) }
    }

    @Test
    fun testMissingRateReturnsMissingRateResultWhenAllSourcesFail() = runTest {
        every { db.getEconomicRate("EUR", "2025-02-28") } returns null
        coEvery { api.fetchRateForDate("EUR", "2025-02-28") } returns null
        every { db.getLatestEconomicRate("EUR", "2025-02-28") } returns null
        coEvery { api.fetchLatestRates() } returns emptyMap()

        val result = rateRepo.getRateForCurrencyAndDate("EUR", "2025-02-28")

        assertTrue(result is RateResult.MissingRate)
        val missing = result as RateResult.MissingRate
        assertEquals("EUR", missing.code)
        assertEquals("2025-02-28", missing.requestedDate)
    }

    // =========================================================================
    // 5. PRUEBAS DE AUDITORIA REPOSITORY
    // =========================================================================

    @Test
    fun testAuditoriaRepoGetAuditEventsDelegatesToDatabase() {
        val event = AuditEvent("Gasto registrado", "tec1", 1000L)
        every { db.auditEvents() } returns listOf(event)

        val events = auditoriaRepo.getAuditEvents()

        assertEquals(1, events.size)
        assertEquals("Gasto registrado", events[0].detail)
        verify { db.auditEvents() }
    }
}
