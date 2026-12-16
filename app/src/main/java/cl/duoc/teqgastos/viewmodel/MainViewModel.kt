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
import java.io.File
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


    // Consultar si una rendición ya tiene un pago registrado.
    fun isPaid(reportId: String): Boolean {
        return rendicionRepository.isPaid(reportId)
    }

    // Obtener los registros de auditoría.
    fun getAuditEvents(): List<AuditEvent> {
        return auditoriaRepository.getAuditEvents()
    }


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

    // Estado de Rendiciones Pendientes para Jefatura (Remotas / TiDB Cloud)
    var remotePendingReports by mutableStateOf<List<Report>>(emptyList())
        private set

    var isSubmittingDecision by mutableStateOf(false)
        private set

    var decisionHistory by mutableStateOf<
            List<cl.duoc.teqgastos.data.remote.dto.ReportDecisionResponse>
            >(emptyList())
        private set

    init {
        restoreSession()
    }

    fun loadPendingReportsForJefatura() {
        val user = currentUser
        if (user?.rol != "JEFATURA") return

        viewModelScope.launch {
            try {
                val remoteReports = rendicionRepository.getRemoteReports()
                remotePendingReports = remoteReports.filter { it.state == "PENDIENTE_JEFATURA" }
            } catch (e: Exception) {
                val localReports = rendicionRepository.getReports(null)
                remotePendingReports = localReports.filter { it.state == "PENDIENTE_JEFATURA" }
                noticeMessage = "⚠️ Sin conexión con el servidor. Mostrando rendiciones pendientes locales."
            }
        }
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
                if (user.rol == "JEFATURA") loadPendingReportsForJefatura()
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
                if (user.rol == "JEFATURA") loadPendingReportsForJefatura()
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
            if (user.rol == "JEFATURA") loadPendingReportsForJefatura()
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

        if (screen == "pending_reports" && user.rol == "JEFATURA") {
            loadPendingReportsForJefatura()
        }

        currentScreen = screen
    }

    fun selectReport(reportId: String) {
        currentReportId = reportId
        currentScreen = "detail"

        if (currentUser?.rol == "JEFATURA") {
            loadDecisionHistory(reportId)
        }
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

            // 3. Crear en el backend mediante POST (con control de duplicados)
            viewModelScope.launch {
                try {
                    val checkRes = rendicionRepository.getRemoteReportById(report.id)
                    val response = if (checkRes.isSuccessful) {
                        checkRes // Ya existe en el backend, no repetir POST
                    } else {
                        rendicionRepository.createRemoteReport(report)
                    }

                    if (response.isSuccessful) {
                        setNotice("✓ Rendición creada y sincronizada con el servidor (POST)")
                    } else {
                        setNotice("⚠️ Rendición guardada localmente. Error al sincronizar: ${response.code()}")
                    }
                } catch (e: Exception) {
                    setNotice("⚠️ Rendición guardada localmente. Sin conexión con el servidor (pendiente).")
                }
            }
        }
    }


    fun updateReport(report: Report, title: String, center: String) {
        val user = currentUser ?: return
        runAction {
            rendicionRepository.updateReport(report.id, title, center)
            setNotice("✓ Rendición actualizada localmente")
            reload()

            val updatedReport = rendicionRepository
                .getReports(user.id)
                .firstOrNull { it.id == report.id } ?: report

            viewModelScope.launch {
                try {
                    val response = rendicionRepository.syncReport(updatedReport)
                    if (response.isSuccessful) {
                        setNotice("✓ Rendición actualizada y sincronizada con el servidor (PUT)")
                        reload()
                    } else {
                        setNotice("⚠️ Rendición actualizada localmente, pero falló la sincronización (Error ${response.code()})")
                        reload()
                    }
                } catch (e: Exception) {
                    setNotice("⚠️ Rendición actualizada localmente. Sin conexión con el servidor.")
                    reload()
                }
            }
        }
    }

    fun deleteReport(report: Report) {
        val user = currentUser ?: return
        if (report.owner != user.id || report.state != "BORRADOR") {
            setNotice("No se puede eliminar esta rendición")
            return
        }

        runAction {
            rendicionRepository.deleteReport(report.id, user.id)
            currentReportId = ""
            currentScreen = "home"
            setNotice("✓ Rendición eliminada localmente")
            reload()

            viewModelScope.launch {
                try {
                    val response = rendicionRepository.deleteRemoteReport(report.id)
                    if (response.isSuccessful) {
                        setNotice("✓ Rendición eliminada del servidor (DELETE)")
                        reload()
                    } else {
                        setNotice("⚠️ Rendición eliminada localmente, pero el servidor rechazó la eliminación (${response.code()})")
                        reload()
                    }
                } catch (e: Exception) {
                    setNotice("⚠️ Rendición eliminada localmente. Sin conexión con el servidor.")
                    reload()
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
        val expenseId = gastoRepository.addExpense(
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
        setNotice("Gasto registrado correctamente en SQLite local")
        reload()
        currentScreen = "detail"

        viewModelScope.launch {
            try {
                val expense = gastoRepository.getExpenseById(expenseId)
                if (expense != null) {
                    val checkRes = gastoRepository.getRemoteExpenseById(expenseId)
                    val createRes = if (checkRes.isSuccessful) {
                        checkRes
                    } else {
                        gastoRepository.createRemoteExpense(expense)
                    }

                    if (createRes.isSuccessful) {
                        if (receipt.isNotBlank()) {
                            val file = File(receipt)
                            if (file.exists() && file.length() > 0) {
                                gastoRepository.uploadReceipt(expenseId, file)
                            }
                        }
                        setNotice("✓ Gasto creado y sincronizado con el servidor (POST)")
                        reload()
                    } else {
                        setNotice("⚠️ Gasto guardado localmente, pendiente de sincronización remota (${createRes.code()})")
                        reload()
                    }
                }
            } catch (e: Exception) {
                setNotice("⚠️ Gasto guardado localmente. Sin conexión con el servidor.")
                reload()
            }
        }
    }

    fun downloadReceiptFromServer(expense: Expense, context: Context, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val res = gastoRepository.getReceiptFromServer(expense.id)
                if (res.isSuccessful && res.body() != null) {
                    val bytes = res.body()!!.bytes()
                    if (bytes.isNotEmpty()) {
                        val file = File(context.filesDir, "receipts/remote_${expense.id}.jpg")
                        file.parentFile?.mkdirs()
                        file.writeBytes(bytes)
                        gastoRepository.updateExpenseReceiptPathDirectly(expense.id, file.absolutePath)
                        reload()
                        onComplete(file.absolutePath)
                        return@launch
                    }
                }
            } catch (_: Exception) {
            }
            onComplete("")
        }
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

        if (receiptPath.isNotBlank()) {
            viewModelScope.launch {
                try {
                    val file = File(receiptPath)
                    if (file.exists() && file.length() > 0) {
                        val response = gastoRepository.uploadReceipt(expenseId, file)
                        if (response.isSuccessful) {
                            setNotice("✓ Comprobante sincronizado con el servidor (Multipart)")
                            reload()
                        } else {
                            setNotice("⚠️ Comprobante guardado localmente, pendiente de sincronización (${response.code()})")
                            reload()
                        }
                    }
                } catch (e: Exception) {
                    setNotice("⚠️ Comprobante guardado localmente. Sin conexión con el servidor.")
                    reload()
                }
            }
        } else {
            viewModelScope.launch {
                try {
                    val response = gastoRepository.deleteReceipt(expenseId)
                    if (response.isSuccessful) {
                        setNotice("✓ Comprobante eliminado también en el servidor")
                        reload()
                    } else {
                        setNotice("⚠️ Comprobante eliminado localmente. Eliminación pendiente en servidor (${response.code()})")
                        reload()
                    }
                } catch (e: Exception) {
                    setNotice("⚠️ Comprobante eliminado localmente. Sin conexión con el servidor.")
                    reload()
                }
            }
        }
    }

    fun deleteExpense(report: Report, expenseId: String) {
        val user = currentUser ?: return
        runAction {
            gastoRepository.deleteExpense(report, expenseId, user.id)
        }
    }


    fun submitReport(report: Report) {
        try {
            val expenses = gastoRepository.getExpenses(report.id)
            require(expenses.isNotEmpty()) { "Ingrese al menos un gasto" }
            require(expenses.all { it.receiptPath.isNotBlank() && File(it.receiptPath).exists() }) {
                "No puedes enviar esta rendición porque tiene gastos sin comprobante. Adjunta nuevamente los comprobantes faltantes"
            }

            if (report.state == "BORRADOR") {
                rendicionRepository.submit(report)
            } else if (report.state != "ENVIO_PENDIENTE") {
                noticeMessage = "La rendición no se encuentra en estado válido para envío"
                return
            }
            noticeMessage = "Verificando sincronización de rendición y gastos con el servidor..."
            reload()
        } catch (e: Exception) {
            noticeMessage = e.message ?: "No se pudo preparar el envío"
            return
        }

        val updatedReport = rendicionRepository
            .getReports()
            .firstOrNull { it.id == report.id } ?: report

        viewModelScope.launch {
            try {
                // 1. Asegurar que la rendición existe en el backend antes de sincronizar sus gastos
                val checkReportRes = rendicionRepository.getRemoteReportById(updatedReport.id)
                if (checkReportRes.code() == 404) {
                    val createReportRes = rendicionRepository.createRemoteReport(
                        updatedReport.copy(state = "BORRADOR")
                    )
                    if (!createReportRes.isSuccessful) {
                        noticeMessage = "⚠️ Rendición guardada localmente, pero falló la sincronización inicial de la rendición (POST error ${createReportRes.code()})."
                        reload()
                        return@launch
                    }
                } else if (!checkReportRes.isSuccessful) {
                    noticeMessage = "⚠️ No se pudo verificar la rendición en el servidor (HTTP ${checkReportRes.code()}). Envío detenido."
                    reload()
                    return@launch
                }

                // 2. Sincronizar todos los gastos locales y sus comprobantes
                val localExpenses = gastoRepository.getExpenses(updatedReport.id)
                for (exp in localExpenses) {
                    val checkExpRes = gastoRepository.getRemoteExpenseById(exp.id)
                    if (checkExpRes.code() == 404) {
                        val createExpRes = gastoRepository.createRemoteExpense(exp)
                        if (!createExpRes.isSuccessful) {
                            noticeMessage = "⚠️ No se pudo sincronizar el gasto '${exp.provider}' con el servidor (POST error ${createExpRes.code()}). Envío detenido."
                            reload()
                            return@launch
                        }
                    } else if (!checkExpRes.isSuccessful) {
                        noticeMessage = "⚠️ No se pudo verificar el gasto '${exp.provider}' en el servidor (HTTP ${checkExpRes.code()}). Envío detenido."
                        reload()
                        return@launch
                    }

                    if (exp.receiptPath.isNotBlank()) {
                        val receiptFile = File(exp.receiptPath)
                        if (receiptFile.exists() && receiptFile.length() > 0) {
                            val uploadRes = gastoRepository.uploadReceipt(exp.id, receiptFile)
                            if (!uploadRes.isSuccessful) {
                                noticeMessage = "⚠️ No se pudo subir el comprobante del gasto '${exp.provider}' al servidor (Multipart error ${uploadRes.code()}). Envío detenido."
                                reload()
                                return@launch
                            }
                        } else {
                            noticeMessage = "⚠️ El comprobante físico del gasto '${exp.provider}' no existe localmente. Envío detenido."
                            reload()
                            return@launch
                        }
                    }
                }

                // 3. Cambiar el estado en el servidor solo con el endpoint específico de envío
                val response = rendicionRepository.sendRemoteReport(updatedReport.id)
                if (response.code() == 200) {
                    rendicionRepository.updateReportState(report.id, "PENDIENTE_JEFATURA")
                    noticeMessage = "✓ Rendición y todos sus gastos sincronizados correctamente con Jefatura."
                    reload()
                } else if (response.code() == 409) {
                    noticeMessage = "⚠️ El servidor rechazó el envío (409): la rendición debe estar en BORRADOR y cumplir las validaciones. No se cambió el estado local."
                    reload()
                } else if (response.code() == 404) {
                    noticeMessage = "⚠️ El servidor no encontró la rendición al enviarla (404). No se cambió el estado local."
                    reload()
                } else {
                    noticeMessage = "⚠️ Falló el envío de la rendición (HTTP ${response.code()}). No se cambió el estado local."
                    reload()
                }
            } catch (e: Exception) {
                noticeMessage = "⚠️ Sin conexión con el servidor. La rendición continúa pendiente de sincronización; puedes reintentar el envío."
                reload()
            }
        }
    }


    fun demoDeliver(reportId: String) {
        runAction {
            rendicionRepository.demoDeliver(reportId)
        }
    }

    fun approveOrReject(report: Report, decision: String, reason: String) {
        val user = currentUser

        if (user == null || user.rol != "JEFATURA") {
            setNotice("Acceso denegado: función exclusiva para Jefatura")
            return
        }

        if (report.state != "PENDIENTE_JEFATURA") {
            setNotice("Esta rendición ya no está pendiente de revisión")
            return
        }

        if (isSubmittingDecision) return

        val action = when (decision) {
            "APROBADO_JEFATURA" -> "APROBAR"
            "OBSERVADO" -> "OBSERVAR"
            "RECHAZADO" -> "RECHAZAR"
            else -> {
                setNotice("Decisión no válida")
                return
            }
        }

        if ((action == "OBSERVAR" || action == "RECHAZAR") && reason.isBlank()) {
            setNotice("Debes ingresar un motivo para esta decisión")
            return
        }

        viewModelScope.launch {
            isSubmittingDecision = true

            try {
                val response = rendicionRepository.submitRemoteDecision(
                    reportId = report.id,
                    action = action,
                    reason = reason.trim().ifBlank { null },
                    actor = user.id
                )

                if (response.isSuccessful && response.body() != null) {
                    rendicionRepository.decide(
                        report,
                        user.id,
                        decision,
                        reason
                    )

                    setNotice("✓ Decisión registrada correctamente en el servidor")
                    loadPendingReportsForJefatura()
                    reload()
                } else {
                    setNotice(
                        "No se pudo registrar la decisión en el servidor. Error ${response.code()}. La rendición sigue pendiente."
                    )
                }
            } catch (e: Exception) {
                setNotice(
                    "Error de conexión. La decisión no se registró y la rendición sigue pendiente."
                )
            } finally {
                isSubmittingDecision = false
            }
        }
    }



    fun loadDecisionHistory(reportId: String) {
        viewModelScope.launch {
            try {
                decisionHistory = rendicionRepository.getRemoteDecisionHistory(reportId)
            } catch (e: Exception) {
                decisionHistory = emptyList()
                setNotice("No se pudo cargar el historial de decisiones")
            }
        }
    }



    fun finalApprove(report: Report) {
        val user = currentUser ?: return

        if (user.rol != "FINANZAS") {
            noticeMessage = "Acceso denegado: función exclusiva para Finanzas"
            return
        }

        viewModelScope.launch {
            try {
                // 1. Consultar primero el estado real en el servidor.
                val remoteResponse =
                    rendicionRepository.getRemoteReportById(report.id)

                if (!remoteResponse.isSuccessful || remoteResponse.body() == null) {
                    noticeMessage = "No se pudo consultar el estado en el servidor"
                    return@launch
                }

                val remoteReport = remoteResponse.body()!!

                // 2. Si ya está aprobada, actualizar SQLite y no repetir la operación.
                if (remoteReport.state == "APROBADO_FINANZAS") {
                    rendicionRepository.updateReportState(
                        report.id,
                        "APROBADO_FINANZAS"
                    )
                    noticeMessage = "Esta rendición ya tiene aprobación final"
                    reload()
                    return@launch
                }

                // 3. Solo permitir la aprobación desde el estado correcto.
                if (remoteReport.state != "APROBADO_JEFATURA") {
                    rendicionRepository.updateReportState(
                        report.id,
                        remoteReport.state
                    )
                    noticeMessage =
                        "No se puede aprobar. Estado actual: ${remoteReport.state}"
                    reload()
                    return@launch
                }

                // 4. Enviar la aprobación al backend.
                val response = rendicionRepository.submitRemoteFinanceApproval(
                    reportId = report.id,
                    responsible = user.id
                )

                if (response.isSuccessful && response.body() != null) {
                    rendicionRepository.updateReportState(
                        report.id,
                        "APROBADO_FINANZAS"
                    )
                    noticeMessage = "Aprobación final registrada correctamente"
                    reload()
                } else if (response.code() == 409) {
                    // Si otra operación cambió el estado, sincronizarlo.
                    val latest = rendicionRepository.getRemoteReportById(report.id)

                    if (latest.isSuccessful && latest.body() != null) {
                        rendicionRepository.updateReportState(
                            report.id,
                            latest.body()!!.state
                        )
                    }

                    noticeMessage = "La rendición ya fue procesada. Se actualizó su estado."
                    reload()
                } else {
                    noticeMessage = "No se pudo aprobar: HTTP ${response.code()}"
                }

            } catch (e: Exception) {
                noticeMessage = e.message ?: "Error al conectar con el servidor"
            }
        }
    }




    fun recordPayment(report: Report, amount: Long, reference: String) {
        val user = currentUser ?: return

        if (amount <= 0 || reference.isBlank()) {
            noticeMessage = "Ingresa un monto y una referencia válidos"
            return
        }

        viewModelScope.launch {
            try {
                val response = rendicionRepository.submitRemotePayment(
                    reportId = report.id,
                    amount = amount,
                    reference = reference,
                    responsible = user.id
                )

                if (response.isSuccessful && response.body() != null) {
                    rendicionRepository.recordPayment(
                        report,
                        user.id,
                        amount,
                        reference
                    )
                    noticeMessage = "Pago registrado correctamente"
                    reload()
                } else {
                    noticeMessage = "No se pudo registrar el pago: HTTP ${response.code()}"
                }
            } catch (e: Exception) {
                noticeMessage = e.message ?: "Error al conectar con el servidor"
            }
        }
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
