package cl.duoc.teqgastos.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import cl.duoc.teqgastos.model.AuditEvent
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.categories
import cl.duoc.teqgastos.model.paymentMethods
import cl.duoc.teqgastos.utils.money
import java.io.File
import java.util.UUID

/**
 * Helper de SQLite para la base de datos local "teqgastos.db".
 * Mantiene la persistencia de rendiciones, gastos, auditorías, pagos y exportaciones.
 */
class TeqDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "teqgastos.db"
        const val DATABASE_VERSION = 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE reports(id TEXT PRIMARY KEY,owner TEXT NOT NULL,description TEXT NOT NULL,center TEXT NOT NULL,state TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE expenses(id TEXT PRIMARY KEY,reportId TEXT NOT NULL,owner TEXT NOT NULL,category TEXT NOT NULL,amount INTEGER NOT NULL,currency TEXT NOT NULL,provider TEXT NOT NULL,expenseDate TEXT NOT NULL,paymentMethod TEXT NOT NULL,receiptPath TEXT NOT NULL,state TEXT NOT NULL,syncState TEXT NOT NULL,sourceKey TEXT UNIQUE,rate REAL NOT NULL,converted INTEGER NOT NULL,notes TEXT NOT NULL)")
        db.execSQL("CREATE TABLE audits(id INTEGER PRIMARY KEY AUTOINCREMENT,detail TEXT NOT NULL,actor TEXT NOT NULL,time INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE payments(id TEXT PRIMARY KEY,reportId TEXT UNIQUE NOT NULL,amount INTEGER NOT NULL,reference TEXT NOT NULL,actor TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE exports(id TEXT PRIMARY KEY,actor TEXT NOT NULL,createdAt INTEGER NOT NULL,reportCount INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX ix_expenses_report ON expenses(reportId)")
        db.execSQL("CREATE INDEX ix_reports_owner ON reports(owner)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Migration required")
    }

    fun audit(actor: String, info: String) {
        writableDatabase.insert("audits", null, ContentValues().apply {
            put("actor", actor)
            put("detail", info)
            put("time", System.currentTimeMillis())
        })
    }

    fun reports(owner: String? = null): List<Report> {
        val selection = if (owner == null) null else "owner=?"
        val args = if (owner == null) null else arrayOf(owner)
        val result = mutableListOf<Report>()
        readableDatabase.query("reports", null, selection, args, null, null, "createdAt DESC")
            .use { c ->
                while (c.moveToNext()) {
                    result.add(
                        Report(
                            c.getString(c.getColumnIndexOrThrow("id")) ?: "",
                            c.getString(c.getColumnIndexOrThrow("owner")) ?: "",
                            c.getString(c.getColumnIndexOrThrow("description")) ?: "",
                            c.getString(c.getColumnIndexOrThrow("center")) ?: "",
                            c.getString(c.getColumnIndexOrThrow("state")) ?: "",
                            c.getLong(c.getColumnIndexOrThrow("createdAt"))
                        )
                    )
                }
            }
        return result
    }

    fun createReport(owner: String, title: String, center: String): String {
        require(title.isNotBlank() && center.isNotBlank()) { "Título y centro de costo no pueden estar vacíos" }
        val id = UUID.randomUUID().toString()
        writableDatabase.insertOrThrow("reports", null, ContentValues().apply {
            put("id", id)
            put("owner", owner)
            put("description", title.trim())
            put("center", center.trim())
            put("state", "BORRADOR")
            put("createdAt", System.currentTimeMillis())
        })
        audit(owner, "Rendición creada: $id")
        return id
    }

    fun expenses(reportId: String? = null): List<Expense> {
        val out = mutableListOf<Expense>()
        val selection = if (reportId == null) null else "reportId=?"
        val args = if (reportId == null) null else arrayOf(reportId)
        readableDatabase.query("expenses", null, selection, args, null, null, "rowid DESC")
            .use { c ->
                fun s(k: String): String = c.getString(c.getColumnIndexOrThrow(k)) ?: ""
                while (c.moveToNext()) {
                    out.add(
                        Expense(
                            s("id"),
                            s("reportId"),
                            s("owner"),
                            s("category"),
                            c.getLong(c.getColumnIndexOrThrow("amount")),
                            s("currency"),
                            s("provider"),
                            s("expenseDate"),
                            s("paymentMethod"),
                            s("receiptPath"),
                            s("state"),
                            s("syncState"),
                            s("sourceKey"),
                            c.getDouble(c.getColumnIndexOrThrow("rate")),
                            c.getLong(c.getColumnIndexOrThrow("converted")),
                            s("notes")
                        )
                    )
                }
            }
        return out
    }

    fun getExpenseById(id: String): Expense? {
        return expenses().firstOrNull { it.id == id }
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
        require(report.state == "BORRADOR") { "La rendición ya fue enviada" }
        require(category in categories && amount > 0 && provider.isNotBlank() && date.isNotBlank() && method in paymentMethods) { "Campos obligatorios inválidos" }
        require(currency == "CLP" || rate > 0) { "Ingrese un indicador válido" }
        if (sourceKey.isNotBlank() && expenses().any { it.sourceKey == sourceKey }) throw IllegalArgumentException(
            "Traslado ya importado"
        )
        if (receipt.isNotBlank() && expenses().any { it.receiptPath == receipt }) throw IllegalArgumentException(
            "Comprobante ya registrado"
        )
        val id = UUID.randomUUID().toString()
        val values = ContentValues().apply {
            put("id", id)
            put("reportId", report.id)
            put("owner", report.owner)
            put("category", category)
            put("amount", amount)
            put("currency", currency)
            put("provider", provider.trim())
            put("expenseDate", date)
            put("paymentMethod", method)
            put("receiptPath", receipt)
            put("notes", notes.trim())
            put("state", "BORRADOR")
            put("syncState", "PENDIENTE")
            put("sourceKey", if (sourceKey.isBlank()) null else sourceKey)
            put("rate", rate)
            put("converted", if (currency == "CLP") amount else (amount * rate).toLong())
        }
        writableDatabase.insertOrThrow("expenses", null, values)
        audit(report.owner, "Gasto registrado: $id")
        return id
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
        require(report.state == "BORRADOR") { "Solo se pueden modificar gastos de rendiciones en estado BORRADOR" }
        require(category in categories && amount > 0 && provider.isNotBlank() && date.isNotBlank() && method in paymentMethods) { "Campos obligatorios inválidos" }
        require(currency == "CLP" || rate > 0) { "Ingrese un indicador de cambio válido" }

        val converted = if (currency == "CLP") amount else (amount * rate).toLong()
        val values = ContentValues().apply {
            put("category", category)
            put("amount", amount)
            put("currency", currency)
            put("provider", provider.trim())
            put("expenseDate", date)
            put("paymentMethod", method)
            put("receiptPath", receipt)
            put("notes", notes.trim())
            put("rate", rate)
            put("converted", converted)
        }

        val rows = writableDatabase.update(
            "expenses",
            values,
            "id=? AND reportId=?",
            arrayOf(expenseId, report.id)
        )
        require(rows > 0) { "No se encontró el gasto a actualizar" }
        audit(actor, "Gasto modificado: $expenseId (${money(converted)})")
    }

    fun updateExpenseReceipt(
        report: Report,
        expenseId: String,
        receiptPath: String,
        actor: String
    ) {
        require(report.state == "BORRADOR") { "Solo se pueden modificar comprobantes de rendiciones en estado BORRADOR" }
        require(receiptPath.isNotBlank()) { "Ruta de comprobante inválida" }

        val values = ContentValues().apply {
            put("receiptPath", receiptPath)
        }

        val rows = writableDatabase.update(
            "expenses",
            values,
            "id=? AND reportId=?",
            arrayOf(expenseId, report.id)
        )
        require(rows > 0) { "No se encontró el gasto a actualizar" }
        audit(actor, "Comprobante adjuntado/actualizado en gasto: $expenseId")
    }

    fun deleteExpense(
        report: Report,
        expenseId: String,
        actor: String
    ) {
        require(report.state == "BORRADOR") { "Solo se pueden eliminar gastos de rendiciones en estado BORRADOR" }

        val targetExpense = getExpenseById(expenseId)
        val rows = writableDatabase.delete(
            "expenses",
            "id=? AND reportId=?",
            arrayOf(expenseId, report.id)
        )
        require(rows > 0) { "No se encontró el gasto a eliminar" }

        // Clean up orphan receipt file if exists
        targetExpense?.receiptPath?.takeIf { it.isNotBlank() }?.let { path ->
            if (expenses().none { it.receiptPath == path }) {
                try {
                    File(path).delete()
                } catch (_: Exception) {
                }
            }
        }

        audit(actor, "Gasto eliminado: $expenseId")
    }

    fun submit(report: Report) {
        require(report.state == "BORRADOR") { "Solo se pueden enviar rendiciones en estado BORRADOR" }
        val expenses = expenses(report.id)
        require(expenses.isNotEmpty()) { "Ingrese al menos un gasto" }
        require(expenses.all { it.receiptPath.isNotBlank() }) { "Todos los gastos deben tener comprobante" }
        writableDatabase.update(
            "reports",
            ContentValues().apply { put("state", "ENVIO_PENDIENTE") },
            "id=?",
            arrayOf(report.id)
        )
        audit(report.owner, "Envío pendiente de servidor: ${report.id}")
    }

    fun demoDeliver(reportId: String) {
        writableDatabase.update(
            "reports",
            ContentValues().apply { put("state", "PENDIENTE_JEFATURA") },
            "id=? AND state=?",
            arrayOf(reportId, "ENVIO_PENDIENTE")
        )
        audit("SISTEMA_DEMO", "Recepción simulada: $reportId")
    }

    fun decide(report: Report, actor: String, decision: String, reason: String) {
        require(
            decision in listOf(
                "APROBADO_JEFATURA",
                "OBSERVADO",
                "RECHAZADO"
            )
        ) { "Decisión inválida" }
        require(report.state == "PENDIENTE_JEFATURA") { "Estado de rendición no permite decisión" }
        if (decision != "APROBADO_JEFATURA") require(reason.isNotBlank()) { "Ingrese motivo" }
        writableDatabase.update(
            "reports",
            ContentValues().apply { put("state", decision) },
            "id=? AND state='PENDIENTE_JEFATURA'",
            arrayOf(report.id)
        )
        audit(actor, "Decisión $decision ${report.id}: $reason")
    }

    fun finalApprove(report: Report, actor: String) {
        require(report.state == "APROBADO_JEFATURA") { "Rendición requiere aprobación de jefatura previa" }
        writableDatabase.update(
            "reports",
            ContentValues().apply { put("state", "APROBADO_FINANZAS") },
            "id=?",
            arrayOf(report.id)
        )
        audit(actor, "Aprobación final: ${report.id}")
    }

    fun recordPayment(report: Report, actor: String, amount: Long, reference: String) {
        require(report.state == "APROBADO_FINANZAS" && amount > 0 && reference.isNotBlank()) { "Verifique estado, monto y referencia" }
        writableDatabase.insertOrThrow("payments", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString())
            put("reportId", report.id)
            put("amount", amount)
            put("reference", reference.trim())
            put("actor", actor)
            put("createdAt", System.currentTimeMillis())
        })
        audit(actor, "Pago externo registrado: ${report.id} ${money(amount)}")
    }

    fun paid(reportId: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM payments WHERE reportId=?", arrayOf(reportId))
            .use { it.moveToFirst() }

    fun auditEvents(): List<AuditEvent> {
        val out = mutableListOf<AuditEvent>()
        readableDatabase.rawQuery(
            "SELECT detail, actor, time FROM audits ORDER BY id DESC LIMIT 100",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    AuditEvent(
                        c.getString(0) ?: "",
                        c.getString(1) ?: "",
                        c.getLong(2)
                    )
                )
            }
        }
        return out
    }

    fun logExport(actor: String, count: Int) {
        writableDatabase.insert("exports", null, ContentValues().apply {
            put("id", UUID.randomUUID().toString())
            put("actor", actor)
            put("createdAt", System.currentTimeMillis())
            put("reportCount", count)
        })
        audit(actor, "CSV de demostración exportado: $count rendiciones")
    }
}
