package cl.duoc.teqgastos.viewmodel

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.duoc.teqgastos.data.local.SessionManager
import cl.duoc.teqgastos.data.local.TeqDatabase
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
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * ViewModel principal que orquesta el estado de la aplicación, autenticación, sesión,
 * navegación y comunicación con los repositorios de Usuarios, Rendiciones, Gastos, Auditoría e Indicadores Económicos.
 */
class MainViewModel(
    val userRepository: UserRepository,
    val rendicionRepository: RendicionRepository,
    val gastoRepository: GastoRepository,
    val auditoriaRepository: AuditoriaRepository,
    val economicRateRepository: EconomicRateRepository,
    val sessionManager: SessionManager
) : ViewModel() {

    var currentUser by mutableStateOf<User?>(null)
        private set

    var currentScreen by mutableStateOf("login")
        private set

    var currentReportId by mutableStateOf("")
        private set

    var noticeMessage by mutableStateOf("")
        private set

    var editingExpense by mutableStateOf<Expense?>(null)
        private set

    var refreshTrigger by mutableIntStateOf(0)
        private set

    // Estado del formulario de login
    var loginEmail by mutableStateOf("")
        private set

    var loginPassword by mutableStateOf("")
        private set

    var isPasswordVisible by mutableStateOf(false)
        private set

    var loginError by mutableStateOf("")
        private set

    var isLoginLoading by mutableStateOf(false)
        private set

    // Estado de configuración multimoneda para informes de Finanzas
    var selectedCurrencies by mutableStateOf(setOf("CLP", "USD", "UF"))
        private set

    var ratesMap by mutableStateOf<Map<String, EconomicRate>>(emptyMap())
        private set

    var isFetchingRates by mutableStateOf(false)
        private set

    var missingRatesWarning by mutableStateOf<List<String>>(emptyList())
        private set

    // Estado del Módulo de Exportación al ERP (3 Pestañas / Modalidades)
    var exportSelectedTab by mutableIntStateOf(0)

    var exportedReportIdsSet by mutableStateOf<Set<String>>(emptySet())
        private set

    var exportHistoryRecords by mutableStateOf<List<ExportRecord>>(emptyList())
        private set

    // Modalidad A: Exportación Normal por Lotes
    var normalPeriodFilter by mutableStateOf("TODAS_PENDIENTES")
    var normalStartDate by mutableStateOf("")
    var normalEndDate by mutableStateOf("")

    // Modalidad B: Exportación Personalizada
    var customSearchQuery by mutableStateOf("")
    var customFilterCenter by mutableStateOf("TODOS")
    var customFilterExportStatus by mutableStateOf("PENDIENTES")

    init {
        restoreSession()
    }

    /**
     * Intenta restaurar la sesión guardada al iniciar la aplicación.
     */
    private fun restoreSession() {
        val savedUserId = sessionManager.getSavedUserId()
        if (savedUserId != null) {
            val user = userRepository.getUserById(savedUserId)
            if (user != null && user.activo) {
                currentUser = user
                currentScreen = "home"
                noticeMessage = "Sesión restaurada como ${user.nombre}"
                loadExportData()
            } else {
                sessionManager.clearSession()
                currentUser = null
                currentScreen = "login"
            }
        } else {
            currentUser = null
            currentScreen = "login"
        }
    }

    fun loadExportData() {
        try {
            exportedReportIdsSet = rendicionRepository.getExportedReportIds()
            exportHistoryRecords = rendicionRepository.getExportRecords()
        } catch (_: Exception) {
        }
    }

    fun setExportTab(index: Int) {
        exportSelectedTab = index
        loadExportData()
    }

    fun onLoginEmailChange(newEmail: String) {
        loginEmail = newEmail
        if (loginError.isNotBlank()) loginError = ""
    }

    fun onLoginPasswordChange(newPassword: String) {
        loginPassword = newPassword
        if (loginError.isNotBlank()) loginError = ""
    }

    fun togglePasswordVisibility() {
        isPasswordVisible = !isPasswordVisible
    }

    fun fillDemoCredentials(email: String, pass: String) {
        loginEmail = email
        loginPassword = pass
        loginError = ""
    }

    /**
     * Valida credenciales e inicia sesión.
     */
    fun login() {
        if (loginEmail.isBlank() || loginPassword.isBlank()) {
            loginError = "Por favor ingrese correo electrónico y contraseña"
            return
        }

        isLoginLoading = true
        loginError = ""

        val result = userRepository.authenticate(loginEmail, loginPassword)
        when (result) {
            is AuthResult.Success -> {
                val user = result.user
                sessionManager.saveSession(user.id, user.email)
                currentUser = user
                currentScreen = "home"
                loginEmail = ""
                loginPassword = ""
                loginError = ""
                noticeMessage = "Sesión iniciada correctamente"
                loadExportData()
            }
            is AuthResult.Error -> {
                loginError = result.message
            }
        }
        isLoginLoading = false
    }

    /**
     * Cierra la sesión activa y regresa a la pantalla de login.
     */
    fun logout() {
        val lastUser = currentUser
        sessionManager.clearSession()
        currentUser = null
        currentScreen = "login"
        currentReportId = ""
        editingExpense = null
        noticeMessage = if (lastUser != null) "Sesión cerrada para ${lastUser.nombre}" else ""
    }

    fun selectUser(user: User?) {
        if (user == null) {
            logout()
        } else {
            currentUser = user
            currentScreen = "home"
            loadExportData()
        }
    }

    /**
     * Alterna la selección de monedas para el informe multimoneda.
     * La moneda CLP siempre se mantiene obligatoriamente como referencia base.
     */
    fun toggleCurrencySelection(code: String) {
        if (code.equals("CLP", ignoreCase = true)) return // CLP es obligatorio

        val updated = selectedCurrencies.toMutableSet()
        if (updated.contains(code)) {
            updated.remove(code)
        } else {
            updated.add(code)
        }
        selectedCurrencies = updated
    }

    /**
     * Consulta y actualiza los indicadores económicos necesarios para las rendiciones seleccionadas.
     */
    fun fetchRatesForApprovedReports(approvedReports: List<Report>) {
        val user = currentUser
        if (user == null || user.rol != "FINANZAS") {
            setNotice("Acceso denegado: Función exclusiva para Finanzas")
            return
        }

        viewModelScope.launch {
            isFetchingRates = true
            missingRatesWarning = emptyList()

            val newRatesMap = ratesMap.toMutableMap()
            val missingList = mutableListOf<String>()

            val allExpenses = approvedReports.flatMap { getExpenses(it.id) }
            val dates = allExpenses.map { it.expenseDate }.distinct()

            val activeCurrencies = selectedCurrencies.filter { !it.equals("CLP", ignoreCase = true) }

            for (curr in activeCurrencies) {
                for (date in dates) {
                    val key = "${curr}_${date}"
                    if (!newRatesMap.containsKey(key)) {
                        when (val res = economicRateRepository.getRateForCurrencyAndDate(curr, date)) {
                            is RateResult.Success -> {
                                newRatesMap[key] = res.rate
                            }
                            is RateResult.MissingRate -> {
                                missingList.add("$curr para la fecha $date")
                            }
                        }
                    }
                }
            }

            for (date in dates) {
                newRatesMap["CLP_$date"] = EconomicRate("CLP", date, BigDecimal.ONE, "Referencia Base")
            }

            ratesMap = newRatesMap
            missingRatesWarning = missingList
            isFetchingRates = false

            if (missingList.isNotEmpty()) {
                setNotice("Aviso: Existen indicadores no disponibles. Se notificará en el informe.")
            } else {
                setNotice("Indicadores económicos actualizados desde la API pública")
            }
        }
    }

    fun dismissMissingRatesWarning() {
        missingRatesWarning = emptyList()
    }

    /**
     * Registra de forma atómica en SQLite el lote de exportación generado.
     */
    fun recordExportBatch(mode: String, reportsToExport: List<Report>, fileName: String): Boolean {
        val user = currentUser ?: return false
        if (reportsToExport.isEmpty()) return false

        val reportIds = reportsToExport.map { it.id }
        val allExpenses = reportsToExport.flatMap { getExpenses(it.id) }
        val totalClpSum = allExpenses.sumOf { it.converted }

        val countNum = (exportHistoryRecords.size + 1).toString().padStart(4, '0')
        val exportCode = "EXP-2026-$countNum"
        val recordId = "EXP_${System.currentTimeMillis()}"

        val record = ExportRecord(
            id = recordId,
            exportCode = exportCode,
            actor = user.nombre,
            createdAt = System.currentTimeMillis(),
            mode = mode,
            reportCount = reportsToExport.size,
            expenseCount = allExpenses.size,
            totalClp = totalClpSum,
            currencies = selectedCurrencies.joinToString(", "),
            status = "ARCHIVO_GENERADO",
            fileName = fileName,
            reportIds = reportIds
        )

        val success = rendicionRepository.recordExportBatch(record, reportIds)
        if (success) {
            setNotice("✓ Lote $exportCode registrado en el historial de exportaciones ERP")
            loadExportData()
            reload()
        } else {
            setNotice("⚠️ No se pudo registrar el lote en el historial")
        }
        return success
    }

    /**
     * Confirma manualmente que una exportación fue importada con éxito al ERP.
     */
    fun confirmExportImported(exportId: String): Boolean {
        val user = currentUser ?: return false
        val success = rendicionRepository.confirmExportImported(exportId, user.nombre)
        if (success) {
            setNotice("✓ Importación al ERP confirmada para el lote seleccionado")
            loadExportData()
            reload()
        } else {
            setNotice("Error al confirmar la importación al ERP")
        }
        return success
    }

    fun navigateTo(screen: String) {
        val user = currentUser
        if (user == null) {
            currentScreen = "login"
            return
        }

        if (screen == "export" && user.rol != "FINANZAS") {
            noticeMessage = "Acceso denegado: Función exclusiva para Finanzas"
            currentScreen = "home"
            return
        }

        if (screen == "export") {
            loadExportData()
        }

        currentScreen = screen
    }

    fun selectReport(reportId: String) {
        currentReportId = reportId
        currentScreen = "detail"
    }

    fun startAddExpense() {
        editingExpense = null
        currentScreen = "add"
    }

    fun startEditExpense(expense: Expense) {
        editingExpense = expense
        currentScreen = "add"
    }

    fun setNotice(message: String) {
        noticeMessage = message
    }

    fun clearNotice() {
        noticeMessage = ""
    }

    fun reload() {
        refreshTrigger++
    }

    fun runAction(action: () -> Unit) {
        try {
            action()
            noticeMessage = "Operación registrada"
            reload()
        } catch (e: Exception) {
            noticeMessage = e.message ?: "Operación no disponible"
        }
    }

    fun getReports(): List<Report> {
        val user = currentUser
        val ownerFilter = if (user?.rol == "TECNICO") user.id else null
        return rendicionRepository.getReports(ownerFilter)
    }

    fun getExpenses(reportId: String): List<Expense> {
        return gastoRepository.getExpenses(reportId)
    }


    fun createReport(title: String, center: String) {
        val user = currentUser ?: return

        runAction {
            // 1. Guardar primero en SQLite
            val reportId = rendicionRepository.createReport(
                user.id,
                title,
                center
            )

            currentReportId = reportId
            currentScreen = "detail"

            // 2. Recuperar la rendición recién creada
            val report = rendicionRepository
                .getReports(user.id)
                .firstOrNull { it.id == reportId }

            if (report == null) {
                setNotice("Rendición guardada localmente, pero no se pudo preparar el envío")
                return@runAction
            }

            // 3. Enviar la rendición al backend
            viewModelScope.launch {
                try {
                    val response = rendicionRepository.syncReport(report)

                    if (response.isSuccessful) {
                        setNotice("Rendición guardada y sincronizada con el servidor")
                    } else {
                        setNotice(
                            "Rendición guardada localmente. Error del servidor: ${response.code()}"
                        )
                    }

                } catch (e: Exception) {
                    setNotice(
                        "Rendición guardada localmente. No se pudo conectar con el servidor."
                    )
                }
            }
        }
    }


    fun addExpense(
        report: Report,
        category: String,
        amount: Long,
        currency: String,
        provider: String,
        date: String,
        method: String,
        receipt: String,
        notes: String,
        rate: Double
    ) {
        gastoRepository.addExpense(
            report = report,
            category = category,
            amount = amount,
            currency = currency,
            provider = provider,
            date = date,
            method = method,
            receipt = receipt,
            notes = notes,
            rate = rate
        )
        setNotice("Gasto registrado correctamente")
        reload()
        currentScreen = "detail"
    }

    fun updateExpense(
        report: Report,
        expenseId: String,
        category: String,
        amount: Long,
        currency: String,
        provider: String,
        date: String,
        method: String,
        receipt: String,
        notes: String,
        rate: Double
    ) {
        val user = currentUser ?: return
        gastoRepository.updateExpense(
            report = report,
            expenseId = expenseId,
            category = category,
            amount = amount,
            currency = currency,
            provider = provider,
            date = date,
            method = method,
            receipt = receipt,
            notes = notes,
            rate = rate,
            actor = user.id
        )
        setNotice("Gasto actualizado correctamente")
        reload()
        currentScreen = "detail"
    }

    fun updateExpenseReceipt(report: Report, expenseId: String, receiptPath: String) {
        val user = currentUser ?: return
        runAction {
            gastoRepository.updateExpenseReceipt(report, expenseId, receiptPath, user.id)
        }
    }

    fun deleteExpense(report: Report, expenseId: String) {
        val user = currentUser ?: return
        runAction {
            gastoRepository.deleteExpense(report, expenseId, user.id)
        }
    }


    fun submitReport(report: Report) {
        runAction {
            // Primero registra el envío en SQLite
            rendicionRepository.submit(report)

            // Recupera la rendición actualizada
            val updatedReport = rendicionRepository
                .getReports()
                .firstOrNull { it.id == report.id }

            if (updatedReport == null) {
                noticeMessage = "Rendición enviada localmente, pero no se pudo preparar la sincronización."
            } else {
                viewModelScope.launch {
                    try {
                        val response = rendicionRepository.syncReport(updatedReport)

                        noticeMessage = if (response.isSuccessful) {
                            "Rendición enviada y sincronizada correctamente."
                        } else {
                            "Rendición pendiente de sincronización. Error: ${response.code()}"
                        }
                    } catch (e: Exception) {
                        noticeMessage = "Rendición enviada localmente. Sin conexión con el servidor."
                    }
                }
            }
        }
    }


    fun demoDeliver(reportId: String) {
        runAction {
            rendicionRepository.demoDeliver(reportId)
        }
    }

    fun approveOrReject(report: Report, decision: String, reason: String) {
        val user = currentUser ?: return
        runAction {
            rendicionRepository.decide(report, user.id, decision, reason)
        }
    }

    fun finalApprove(report: Report) {
        val user = currentUser ?: return
        runAction {
            rendicionRepository.finalApprove(report, user.id)
        }
    }

    fun recordPayment(report: Report, amount: Long, reference: String) {
        val user = currentUser ?: return
        runAction {
            rendicionRepository.recordPayment(report, user.id, amount, reference)
        }
    }

    fun isPaid(reportId: String): Boolean {
        return rendicionRepository.isPaid(reportId)
    }

    fun getAuditEvents(): List<AuditEvent> {
        return auditoriaRepository.getAuditEvents()
    }

    fun logExport(count: Int) {
        val user = currentUser ?: return
        rendicionRepository.logExport(user.id, count)
        reload()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = TeqDatabase(context)
            val userRepo = UserRepository(db)
            val rendicionRepo = RendicionRepository(db)
            val gastoRepo = GastoRepository(db)
            val auditoriaRepo = AuditoriaRepository(db)
            val economicRateRepo = EconomicRateRepository(db)
            val sessionMgr = SessionManager(context)
            return MainViewModel(userRepo, rendicionRepo, gastoRepo, auditoriaRepo, economicRateRepo, sessionMgr) as T
        }
    }
}
