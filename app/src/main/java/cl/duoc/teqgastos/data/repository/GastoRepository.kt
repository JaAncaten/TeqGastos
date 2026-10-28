package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report

/**
 * Repositorio para la gestión de gastos (Expense) en la base de datos.
 */
class GastoRepository(private val db: TeqDatabase) {

    fun getExpenses(reportId: String? = null): List<Expense> {
        return db.expenses(reportId)
    }

    fun getExpenseById(id: String): Expense? {
        return db.getExpenseById(id)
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
        rate: Double = 1.0,
        sourceKey: String = ""
    ): String {
        return db.addExpense(
            report = report,
            category = category,
            amount = amount,
            currency = currency,
            provider = provider,
            date = date,
            method = method,
            receipt = receipt,
            notes = notes,
            rate = rate,
            sourceKey = sourceKey
        )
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
        rate: Double = 1.0,
        actor: String
    ) {
        db.updateExpense(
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
            actor = actor
        )
    }

    fun updateExpenseReceipt(
        report: Report,
        expenseId: String,
        receiptPath: String,
        actor: String
    ) {
        db.updateExpenseReceipt(report, expenseId, receiptPath, actor)
    }

    fun deleteExpense(
        report: Report,
        expenseId: String,
        actor: String
    ) {
        db.deleteExpense(report, expenseId, actor)
    }
}
