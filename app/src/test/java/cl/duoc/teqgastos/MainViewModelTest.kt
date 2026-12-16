package cl.duoc.teqgastos

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import cl.duoc.teqgastos.data.local.SessionManager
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
import cl.duoc.teqgastos.viewmodel.MainViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.math.BigDecimal
import java.io.File

/**
 * Pruebas unitarias completas para la lógica de negocio, manejo de estados, autenticación,
 * seguridad por roles, filtrados y operaciones en MainViewModel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var userRepo: UserRepository
    private lateinit var rendicionRepo: RendicionRepository
    private lateinit var gastoRepo: GastoRepository
    private lateinit var auditoriaRepo: AuditoriaRepository
    private lateinit var rateRepo: EconomicRateRepository
    private lateinit var sessionManager: SessionManager

    private lateinit var viewModel: MainViewModel

    private val tecnicoUser = User("tec1", "Técnico A", "tecnico1@teqgastos.cl", "TECNICO")
    private val finanzasUser = User("fin1", "Finanzas", "finanzas@teqgastos.cl", "FINANZAS")

    private val sampleReport = Report("rep1", "tec1", "Rendición Concepción", "S1", "BORRADOR", 1000L)
    private val approvedReport = Report("rep2", "tec1", "Rendición Aprobada", "S1", "APROBADO_FINANZAS", 2000L)
    private val sampleExpense = Expense(
        id = "exp1", reportId = "rep1", owner = "tec1", category = "Combustible",
        amount = 50000L, currency = "CLP", provider = "Copec", expenseDate = "2025-02-28",
        paymentMethod = "DINERO_PROPIO", receiptPath = "receipt.jpg", state = "BORRADOR",
        syncState = "PENDIENTE", rate = 1.0, converted = 50000L, notes = "Notas"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        userRepo = mockk(relaxed = true)
        rendicionRepo = mockk(relaxed = true)
        gastoRepo = mockk(relaxed = true)
        auditoriaRepo = mockk(relaxed = true)
        rateRepo = mockk(relaxed = true)
        sessionManager = mockk(relaxed = true)

        // Por defecto, sin sesión guardada
        every { sessionManager.getSavedUserId() } returns null

        viewModel = MainViewModel(
            userRepository = userRepo,
            rendicionRepository = rendicionRepo,
            gastoRepository = gastoRepo,
            auditoriaRepository = auditoriaRepo,
            economicRateRepository = rateRepo,
            sessionManager = sessionManager
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // =========================================================================
    // 1. RESTAURACIÓN DE SESIÓN E INICIALIZACIÓN
    // =========================================================================

    @Test
    fun testInitRestoresSessionWhenValidSavedUserIdExists() {
        every { sessionManager.getSavedUserId() } returns "tec1"
        every { userRepo.getUserById("tec1") } returns tecnicoUser

        val vm = MainViewModel(userRepo, rendicionRepo, gastoRepo, auditoriaRepo, rateRepo, sessionManager)

        assertEquals(tecnicoUser, vm.currentUser)
        assertEquals("home", vm.currentScreen)
        assertTrue(vm.noticeMessage.contains("Técnico A"))
    }

    @Test
    fun testInitClearsSessionWhenSavedUserNotFoundOrInactive() {
        every { sessionManager.getSavedUserId() } returns "inactive_id"
        every { userRepo.getUserById("inactive_id") } returns null

        val vm = MainViewModel(userRepo, rendicionRepo, gastoRepo, auditoriaRepo, rateRepo, sessionManager)

        assertNull(vm.currentUser)
        assertEquals("login", vm.currentScreen)
        verify { sessionManager.clearSession() }
    }

    // =========================================================================
    // 2. FORMULARIO Y LÓGICA DE AUTENTICACIÓN
    // =========================================================================

    @Test
    fun testLoginFailsWhenEmailOrPasswordBlank() {
        viewModel.onLoginEmailChange("")
        viewModel.onLoginPasswordChange("")
        viewModel.login()

        assertTrue(viewModel.loginError.isNotBlank())
        assertNull(viewModel.currentUser)
        assertEquals("login", viewModel.currentScreen)
    }

    @Test
    fun testLoginSuccessUpdatesUserAndNavigatesToHome() {
        every { userRepo.authenticate("tecnico1@teqgastos.cl", "Tecnico123!") } returns AuthResult.Success(tecnicoUser)

        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("Tecnico123!")
        viewModel.login()

        assertEquals(tecnicoUser, viewModel.currentUser)
        assertEquals("home", viewModel.currentScreen)
        assertEquals("", viewModel.loginError)
        assertEquals("", viewModel.loginPassword)
        verify { sessionManager.saveSession("tec1", "tecnico1@teqgastos.cl") }
    }

    @Test
    fun testLoginFailureSetsLoginError() {
        every { userRepo.authenticate("tecnico1@teqgastos.cl", "WrongPassword") } returns AuthResult.Error("Credenciales incorrectas")

        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("WrongPassword")
        viewModel.login()

        assertNull(viewModel.currentUser)
        assertEquals("Credenciales incorrectas", viewModel.loginError)
        assertEquals("login", viewModel.currentScreen)
    }

    @Test
    fun testOnLoginEmailAndChangeClearsLoginError() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Error("Error")
        viewModel.onLoginEmailChange("a@a.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        assertTrue(viewModel.loginError.isNotBlank())

        viewModel.onLoginEmailChange("b@b.cl")
        assertEquals("", viewModel.loginError)
    }

    @Test
    fun testTogglePasswordVisibility() {
        assertFalse(viewModel.isPasswordVisible)
        viewModel.togglePasswordVisibility()
        assertTrue(viewModel.isPasswordVisible)
        viewModel.togglePasswordVisibility()
        assertFalse(viewModel.isPasswordVisible)
    }

    @Test
    fun testFillDemoCredentials() {
        viewModel.fillDemoCredentials("jefatura@teqgastos.cl", "Jefatura123!")

        assertEquals("jefatura@teqgastos.cl", viewModel.loginEmail)
        assertEquals("Jefatura123!", viewModel.loginPassword)
    }

    @Test
    fun testLogoutClearsSessionAndResetsScreenToLogin() {

        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(tecnicoUser)
        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("Tecnico123!")
        viewModel.login()

        viewModel.logout()

        assertNull(viewModel.currentUser)
        assertEquals("login", viewModel.currentScreen)
        assertEquals("", viewModel.currentReportId)
        assertNull(viewModel.editingExpense)
        verify { sessionManager.clearSession() }
    }

    // =========================================================================
    // 3. SEGURIDAD Y NAVEGACIÓN SEGÚN ROL
    // =========================================================================

    @Test
    fun testNavigateToRedirectsToLoginWhenLoggedOut() {
        viewModel.navigateTo("home")

        assertEquals("login", viewModel.currentScreen)
    }

    @Test
    fun testNavigateToExportDeniedForTecnico() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(tecnicoUser)
        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("Tecnico123!")
        viewModel.login()

        viewModel.navigateTo("export")

        assertEquals("home", viewModel.currentScreen)
        assertTrue(viewModel.noticeMessage.contains("Acceso denegado"))
    }

    @Test
    fun testNavigateToExportAllowedForFinanzas() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(finanzasUser)
        viewModel.onLoginEmailChange("finanzas@teqgastos.cl")
        viewModel.onLoginPasswordChange("Finanzas123!")
        viewModel.login()

        viewModel.navigateTo("export")

        assertEquals("export", viewModel.currentScreen)
    }

    // =========================================================================
    // 4. MÓDULO EXPORTACIÓN ERP Y MONEDAS
    // =========================================================================

    @Test
    fun testToggleCurrencySelectionPreventsRemovingClp() {
        viewModel.toggleCurrencySelection("CLP")

        assertTrue(viewModel.selectedCurrencies.contains("CLP"))
    }

    @Test
    fun testToggleCurrencySelectionTogglesOtherCurrencies() {
        assertTrue(viewModel.selectedCurrencies.contains("USD"))

        viewModel.toggleCurrencySelection("USD")
        assertFalse(viewModel.selectedCurrencies.contains("USD"))

        viewModel.toggleCurrencySelection("USD")
        assertTrue(viewModel.selectedCurrencies.contains("USD"))
    }

    @Test
    fun testFetchRatesForApprovedReportsDeniedForTecnico() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(tecnicoUser)
        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        viewModel.fetchRatesForApprovedReports(listOf(approvedReport))

        assertTrue(viewModel.noticeMessage.contains("Acceso denegado"))
        coVerify(exactly = 0) { rateRepo.getRateForCurrencyAndDate(any(), any()) }
    }

    @Test
    fun testFetchRatesForApprovedReportsSuccessForFinanzas() = runTest {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(finanzasUser)
        viewModel.onLoginEmailChange("finanzas@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { gastoRepo.getExpenses("rep2") } returns listOf(sampleExpense)
        coEvery { rateRepo.getRateForCurrencyAndDate("USD", "2025-02-28") } returns RateResult.Success(
            EconomicRate("USD", "2025-02-28", BigDecimal("950.25"))
        )

        viewModel.fetchRatesForApprovedReports(listOf(approvedReport))

        assertFalse(viewModel.isFetchingRates)
        assertTrue(viewModel.ratesMap.containsKey("USD_2025-02-28"))
    }

    @Test
    fun testRecordExportBatchDeniedWhenLoggedOut() {
        val result = viewModel.recordExportBatch("NORMAL_LOTE", listOf(approvedReport), "export.csv")

        assertFalse(result)
    }

    @Test
    fun testRecordExportBatchSuccessForFinanzas() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(finanzasUser)
        viewModel.onLoginEmailChange("finanzas@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { gastoRepo.getExpenses("rep2") } returns listOf(sampleExpense)
        every { rendicionRepo.recordExportBatch(any(), listOf("rep2")) } returns true

        val result = viewModel.recordExportBatch("NORMAL_LOTE", listOf(approvedReport), "export.csv")

        assertTrue(result)
        assertTrue(viewModel.noticeMessage.contains("registrado en el historial"))
    }

    @Test
    fun testConfirmExportImportedSuccess() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(finanzasUser)
        viewModel.onLoginEmailChange("finanzas@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { rendicionRepo.confirmExportImported("exp1", "Finanzas") } returns true

        val result = viewModel.confirmExportImported("exp1")

        assertTrue(result)
        assertTrue(viewModel.noticeMessage.contains("confirmada"))
    }

    // =========================================================================
    // 5. OPERACIONES DE RENDICIONES Y GASTOS
    // =========================================================================

    @Test
    fun testSubmitReportSendsOnlyAfterReportExpensesAndReceiptsAreSynced() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { rendicionRepo.sendRemoteReport("rep1") } returns Response.success(sampleReport)

            viewModel.submitReport(sampleReport)

            coVerifyOrder {
                rendicionRepo.getRemoteReportById("rep1")
                gastoRepo.getRemoteExpenseById("exp1")
                gastoRepo.uploadReceipt("exp1", receiptFile)
                rendicionRepo.sendRemoteReport("rep1")
            }
            verify { rendicionRepo.updateReportState("rep1", "PENDIENTE_JEFATURA") }
        } finally {
            receiptFile.delete()
        }
    }

    @Test
    fun testSubmitReportStopsWhenExpenseSyncFails() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { gastoRepo.getRemoteExpenseById("exp1") } returns
                Response.error(500, "Error de servidor".toResponseBody())

            viewModel.submitReport(sampleReport)

            coVerify(exactly = 0) { rendicionRepo.sendRemoteReport(any()) }
            verify(exactly = 0) { rendicionRepo.updateReportState(any(), any()) }
            assertTrue(viewModel.noticeMessage.contains("Envío detenido"))
        } finally {
            receiptFile.delete()
        }
    }

    @Test
    fun testSubmitReportKeepsLocalStateWhenBackendReturnsConflict() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { rendicionRepo.sendRemoteReport("rep1") } returns
                Response.error(409, "Conflicto".toResponseBody())

            viewModel.submitReport(sampleReport)

            verify(exactly = 0) { rendicionRepo.updateReportState(any(), any()) }
            assertTrue(viewModel.noticeMessage.contains("409"))
            assertTrue(viewModel.noticeMessage.contains("validaciones"))
        } finally {
            receiptFile.delete()
        }
    }

    @Test
    fun testSubmitReportCreatesRemoteDraftBeforeSyncingExpensesWhenMissing() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { rendicionRepo.getRemoteReportById("rep1") } returns
                Response.error(404, "No encontrada".toResponseBody())
            coEvery { rendicionRepo.createRemoteReport(any()) } returns
                Response.success(201, sampleReport)
            coEvery { rendicionRepo.sendRemoteReport("rep1") } returns Response.success(sampleReport)

            viewModel.submitReport(sampleReport)

            coVerifyOrder {
                rendicionRepo.getRemoteReportById("rep1")
                rendicionRepo.createRemoteReport(match { it.state == "BORRADOR" })
                gastoRepo.getRemoteExpenseById("exp1")
                gastoRepo.uploadReceipt("exp1", receiptFile)
                rendicionRepo.sendRemoteReport("rep1")
            }
        } finally {
            receiptFile.delete()
        }
    }

    @Test
    fun testSubmitReportKeepsPendingStateWhenConnectionFails() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { rendicionRepo.getRemoteReportById("rep1") } throws
                java.io.IOException("Sin conexión")

            viewModel.submitReport(sampleReport)

            coVerify(exactly = 0) { rendicionRepo.sendRemoteReport(any()) }
            verify(exactly = 0) { rendicionRepo.updateReportState(any(), any()) }
            assertTrue(viewModel.noticeMessage.contains("reintentar"))
        } finally {
            receiptFile.delete()
        }
    }

    @Test
    fun testSubmitReportDoesNotUpdateLocalStateForSuccessfulNon200Response() {
        val receiptFile = File.createTempFile("teqgastos", ".jpg")
        try {
            prepareReportSubmission(receiptFile)
            coEvery { rendicionRepo.sendRemoteReport("rep1") } returns
                Response.success(202, sampleReport)

            viewModel.submitReport(sampleReport)

            verify(exactly = 0) { rendicionRepo.updateReportState(any(), any()) }
            assertTrue(viewModel.noticeMessage.contains("HTTP 202"))
        } finally {
            receiptFile.delete()
        }
    }

    private fun prepareReportSubmission(receiptFile: File) {
        receiptFile.writeBytes(byteArrayOf(1))
        every { gastoRepo.getExpenses("rep1") } returns
            listOf(sampleExpense.copy(receiptPath = receiptFile.absolutePath))
        every { rendicionRepo.getReports() } returns
            listOf(sampleReport.copy(state = "ENVIO_PENDIENTE"))
        coEvery { rendicionRepo.getRemoteReportById("rep1") } returns Response.success(sampleReport)
        coEvery { gastoRepo.getRemoteExpenseById("exp1") } returns Response.success(sampleExpense)
        coEvery { gastoRepo.uploadReceipt("exp1", receiptFile) } returns Response.success(sampleExpense)
    }

    @Test
    fun testGetReportsFiltersByOwnerForTecnico() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(tecnicoUser)
        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { rendicionRepo.getReports("tec1") } returns listOf(sampleReport)

        val reports = viewModel.getReports()

        assertEquals(1, reports.size)
        verify { rendicionRepo.getReports("tec1") }
    }

    @Test
    fun testGetReportsReturnsAllForFinanzasOrJefatura() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(finanzasUser)
        viewModel.onLoginEmailChange("finanzas@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { rendicionRepo.getReports(null) } returns listOf(sampleReport, approvedReport)

        val reports = viewModel.getReports()

        assertEquals(2, reports.size)
        verify { rendicionRepo.getReports(null) }
    }

    @Test
    fun testCreateReportNavigatesToDetail() {
        every { userRepo.authenticate(any(), any()) } returns AuthResult.Success(tecnicoUser)
        viewModel.onLoginEmailChange("tecnico1@teqgastos.cl")
        viewModel.onLoginPasswordChange("123")
        viewModel.login()

        every { rendicionRepo.createReport("tec1", "Rendición Nuñoa", "S1") } returns "rep3"

        viewModel.createReport("Rendición Nuñoa", "S1")

        assertEquals("rep3", viewModel.currentReportId)
        assertEquals("detail", viewModel.currentScreen)
    }

    @Test
    fun testAddExpenseUpdatesNoticeAndNavigatesToDetail() {
        viewModel.addExpense(
            report = sampleReport, category = "Combustible", amount = 30000L,
            currency = "CLP", provider = "Copec", date = "2025-02-28", method = "DINERO_PROPIO",
            receipt = "receipt.jpg", notes = "Carga", rate = 1.0
        )

        assertEquals("detail", viewModel.currentScreen)
        assertTrue(viewModel.noticeMessage.contains("Gasto"))
        verify { gastoRepo.addExpense(sampleReport, "Combustible", 30000L, "CLP", "Copec", "2025-02-28", "DINERO_PROPIO", "receipt.jpg", "Carga", rate = 1.0) }
    }

    @Test
    fun testStartAddAndEditExpense() {
        viewModel.startAddExpense()
        assertNull(viewModel.editingExpense)
        assertEquals("add", viewModel.currentScreen)

        viewModel.startEditExpense(sampleExpense)
        assertEquals(sampleExpense, viewModel.editingExpense)
        assertEquals("add", viewModel.currentScreen)
    }

    @Test
    fun testSetAndClearNotice() {
        viewModel.setNotice("Mensaje de prueba")
        assertEquals("Mensaje de prueba", viewModel.noticeMessage)

        viewModel.clearNotice()
        assertEquals("", viewModel.noticeMessage)
    }

    @Test
    fun testSetExportTabAndLoadExportData() {
        every { rendicionRepo.getExportedReportIds() } returns setOf("rep2")
        every { rendicionRepo.getExportRecords() } returns emptyList<ExportRecord>()

        viewModel.setExportTab(1)

        assertEquals(1, viewModel.exportSelectedTab)
        assertTrue(viewModel.exportedReportIdsSet.contains("rep2"))
        verify { rendicionRepo.getExportedReportIds() }
        verify { rendicionRepo.getExportRecords() }
    }

    @Test
    fun testGetAuditEventsDelegatesToRepository() {
        val auditEvent = AuditEvent("Prueba auditoría", "tec1", 1000L)
        every { auditoriaRepo.getAuditEvents() } returns listOf(auditEvent)

        val events = viewModel.getAuditEvents()

        assertEquals(1, events.size)
        assertEquals("Prueba auditoría", events[0].detail)
        verify { auditoriaRepo.getAuditEvents() }
    }
}
