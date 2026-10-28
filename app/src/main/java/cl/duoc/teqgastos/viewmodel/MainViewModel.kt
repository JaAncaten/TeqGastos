package cl.duoc.teqgastos.viewmodel

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.data.repository.AuditoriaRepository
import cl.duoc.teqgastos.data.repository.GastoRepository
import cl.duoc.teqgastos.data.repository.RendicionRepository
import cl.duoc.teqgastos.model.AuditEvent
import cl.duoc.teqgastos.model.DemoUser
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report

/**
 * ViewModel principal que orquesta el estado de la aplicación, navegación y comunicación
 * con los repositorios de Rendiciones, Gastos y Auditoría.
 */
class MainViewModel(
    val rendicionRepository: RendicionRepository,
    val gastoRepository: GastoRepository,
    val auditoriaRepository: AuditoriaRepository
) : ViewModel() {

    var currentUser by mutableStateOf<DemoUser?>(null)
        private set

    var currentScreen by mutableStateOf("home")
        private set

    var currentReportId by mutableStateOf("")
        private set

    var noticeMessage by mutableStateOf("")
        private set

    var editingExpense by mutableStateOf<Expense?>(null)
        private set

    var refreshTrigger by mutableIntStateOf(0)
        private set

    fun selectUser(user: DemoUser?) {
        currentUser = user
        currentScreen = "home"
        if (user != null) {
            noticeMessage = "Sesión simulada; no es autenticación real"
        }
    }

    fun navigateTo(screen: String) {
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
            currentReportId = rendicionRepository.createReport(user.id, title, center)
            currentScreen = "detail"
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
            rendicionRepository.submit(report)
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
            val rendicionRepo = RendicionRepository(db)
            val gastoRepo = GastoRepository(db)
            val auditoriaRepo = AuditoriaRepository(db)
            return MainViewModel(rendicionRepo, gastoRepo, auditoriaRepo) as T
        }
    }
}
