package cl.duoc.teqgastos.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import cl.duoc.teqgastos.model.AuditEvent
import cl.duoc.teqgastos.model.AuthResult
import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.User
import cl.duoc.teqgastos.model.categories
import cl.duoc.teqgastos.model.demoUsersSeed
import cl.duoc.teqgastos.model.paymentMethods
import cl.duoc.teqgastos.utils.SecurityUtils
import cl.duoc.teqgastos.utils.Validations
import cl.duoc.teqgastos.utils.money
import java.io.File
import java.math.BigDecimal
import java.util.UUID

/**
 * Helper de SQLite para la base de datos local "teqgastos.db".
 * Mantiene la persistencia de usuarios, rendiciones, gastos, auditorías, pagos, exportaciones, historial e indicadores económicos.
 */
class TeqDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "teqgastos.db"
        const val DATABASE_VERSION = 4
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Activa la verificación estricta de claves foráneas y cascadas en SQLite
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE reports(id TEXT PRIMARY KEY,owner TEXT NOT NULL,description TEXT NOT NULL,center TEXT NOT NULL,state TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE expenses(id TEXT PRIMARY KEY,reportId TEXT NOT NULL,owner TEXT NOT NULL,category TEXT NOT NULL,amount INTEGER NOT NULL,currency TEXT NOT NULL,provider TEXT NOT NULL,expenseDate TEXT NOT NULL,paymentMethod TEXT NOT NULL,receiptPath TEXT NOT NULL,state TEXT NOT NULL,syncState TEXT NOT NULL,sourceKey TEXT UNIQUE,rate REAL NOT NULL,converted INTEGER NOT NULL,notes TEXT NOT NULL)")
        db.execSQL("CREATE TABLE audits(id INTEGER PRIMARY KEY AUTOINCREMENT,detail TEXT NOT NULL,actor TEXT NOT NULL,time INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE payments(id TEXT PRIMARY KEY,reportId TEXT UNIQUE NOT NULL,amount INTEGER NOT NULL,reference TEXT NOT NULL,actor TEXT NOT NULL,createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE users(id TEXT PRIMARY KEY,nombre TEXT NOT NULL,email TEXT UNIQUE NOT NULL,passwordHash TEXT NOT NULL,salt TEXT NOT NULL,rol TEXT NOT NULL,equipo TEXT NOT NULL,activo INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE TABLE economic_rates(code TEXT NOT NULL,date TEXT NOT NULL,value TEXT NOT NULL,source TEXT NOT NULL,fetchedAt INTEGER NOT NULL,PRIMARY KEY(code, date))")

        // Tablas para historial de exportaciones al ERP con restricción de unicidad para evitar duplicados (Versión 4)
        db.execSQL("CREATE TABLE exports(id TEXT PRIMARY KEY,exportCode TEXT UNIQUE NOT NULL,actor TEXT NOT NULL,createdAt INTEGER NOT NULL,mode TEXT NOT NULL,reportCount INTEGER NOT NULL,expenseCount INTEGER NOT NULL,totalClp INTEGER NOT NULL,currencies TEXT NOT NULL,status TEXT NOT NULL,fileName TEXT NOT NULL,confirmedBy TEXT NOT NULL DEFAULT '',confirmedAt INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE export_items(id INTEGER PRIMARY KEY AUTOINCREMENT,exportId TEXT NOT NULL,reportId TEXT UNIQUE NOT NULL,FOREIGN KEY(exportId) REFERENCES exports(id) ON DELETE CASCADE)")

        db.execSQL("CREATE INDEX ix_expenses_report ON expenses(reportId)")
        db.execSQL("CREATE INDEX ix_reports_owner ON reports(owner)")
        db.execSQL("CREATE INDEX ix_users_email ON users(email)")
        db.execSQL("CREATE INDEX ix_economic_rates ON economic_rates(code, date)")
        db.execSQL("CREATE INDEX ix_export_items_report ON export_items(reportId)")
        db.execSQL("CREATE INDEX ix_export_items_export ON export_items(exportId)")

        seedUsers(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS users(id TEXT PRIMARY KEY,nombre TEXT NOT NULL,email TEXT UNIQUE NOT NULL,passwordHash TEXT NOT NULL,salt TEXT NOT NULL,rol TEXT NOT NULL,equipo TEXT NOT NULL,activo INTEGER NOT NULL DEFAULT 1)")
            db.execSQL("CREATE INDEX IF NOT EXISTS ix_users_email ON users(email)")
            seedUsers(db)
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS economic_rates(code TEXT NOT NULL,date TEXT NOT NULL,value TEXT NOT NULL,source TEXT NOT NULL,fetchedAt INTEGER NOT NULL,PRIMARY KEY(code, date))")
            db.execSQL("CREATE INDEX IF NOT EXISTS ix_economic_rates ON economic_rates(code, date)")
        }
        if (oldVersion < 4) {
            // Migración no destructiva de registros legacy de la tabla 'exports' v1/v2/v3 a v4
            db.execSQL("CREATE TABLE IF NOT EXISTS exports_v4(id TEXT PRIMARY KEY,exportCode TEXT UNIQUE NOT NULL,actor TEXT NOT NULL,createdAt INTEGER NOT NULL,mode TEXT NOT NULL,reportCount INTEGER NOT NULL,expenseCount INTEGER NOT NULL,totalClp INTEGER NOT NULL,currencies TEXT NOT NULL,status TEXT NOT NULL,fileName TEXT NOT NULL,confirmedBy TEXT NOT NULL DEFAULT '',confirmedAt INTEGER NOT NULL DEFAULT 0)")
            try {
                db.execSQL("INSERT OR IGNORE INTO exports_v4 (id, exportCode, actor, createdAt, mode, reportCount, expenseCount, totalClp, currencies, status, fileName, confirmedBy, confirmedAt) SELECT id, 'EXP-LEGACY-' || id, actor, createdAt, 'LEGACY', reportCount, 0, 0, 'CLP', 'ARCHIVO_GENERADO', 'exportacion_legacy.csv', '', 0 FROM exports")
                db.execSQL("DROP TABLE IF EXISTS exports")
            } catch (_: Exception) {
            }
            db.execSQL("ALTER TABLE exports_v4 RENAME TO exports")

            db.execSQL("CREATE TABLE IF NOT EXISTS export_items(id INTEGER PRIMARY KEY AUTOINCREMENT,exportId TEXT NOT NULL,reportId TEXT UNIQUE NOT NULL,FOREIGN KEY(exportId) REFERENCES exports(id) ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS ix_export_items_report ON export_items(reportId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS ix_export_items_export ON export_items(exportId)")
        }
    }

    /**
     * Asegura la creación de cuentas de prueba en la primera ejecución sin duplicados.
     */
    fun seedUsers(db: SQLiteDatabase) {
        for (seed in demoUsersSeed) {
            val cleanEmail = seed.email.lowercase().trim()
            val cursor = db.rawQuery("SELECT id FROM users WHERE id = ? OR email = ?", arrayOf(seed.id, cleanEmail))
            val exists = cursor.use { it.moveToFirst() }
            if (!exists) {
                val salt = SecurityUtils.generateSalt()
                val passwordHash = SecurityUtils.hashPassword(seed.rawPassword, salt)
                val values = ContentValues().apply {
                    put("id", seed.id)
                    put("nombre", seed.nombre)
                    put("email", cleanEmail)
                    put("passwordHash", passwordHash)
                    put("salt", salt)
                    put("rol", seed.rol)
                    put("equipo", seed.equipo)
                    put("activo", 1)
                }
                db.insert("users", null, values)
            }
        }
    }

    fun ensureUsersSeeded() {
        try {
            seedUsers(writableDatabase)
        } catch (_: Exception) {
        }
    }

    /**
     * Valida las credenciales de un usuario por correo y contraseña.
     */
    fun authenticateUser(email: String, password: String): AuthResult {
        ensureUsersSeeded()
        val cleanEmail = email.lowercase().trim()

        readableDatabase.query("users", null, "email = ?", arrayOf(cleanEmail), null, null, null).use { c ->
            if (!c.moveToFirst()) {
                audit("SISTEMA_SEGURIDAD", "Intento de inicio de sesión con correo no registrado: $cleanEmail")
                return AuthResult.Error("Credenciales incorrectas")
            }

            val id = c.getString(c.getColumnIndexOrThrow("id"))
            val nombre = c.getString(c.getColumnIndexOrThrow("nombre"))
            val userEmail = c.getString(c.getColumnIndexOrThrow("email"))
            val storedHash = c.getString(c.getColumnIndexOrThrow("passwordHash"))
            val salt = c.getString(c.getColumnIndexOrThrow("salt"))
            val rol = c.getString(c.getColumnIndexOrThrow("rol"))
            val equipo = c.getString(c.getColumnIndexOrThrow("equipo"))
            val activo = c.getInt(c.getColumnIndexOrThrow("activo")) == 1

            if (!activo) {
                audit(id, "Intento de acceso a cuenta inactiva: $cleanEmail")
                return AuthResult.Error("La cuenta se encuentra inactiva")
            }

            val isValid = SecurityUtils.verifyPassword(password, salt, storedHash)
            return if (isValid) {
                audit(id, "Inicio de sesión exitoso: $cleanEmail")
                AuthResult.Success(User(id, nombre, userEmail, rol, equipo, activo))
            } else {
                audit("SISTEMA_SEGURIDAD", "Contraseña incorrecta para usuario: $cleanEmail")
                AuthResult.Error("Credenciales incorrectas")
            }
        }
    }

    /**
     * Obtiene un usuario por su ID.
     */
    fun getUserById(id: String): User? {
        ensureUsersSeeded()
        readableDatabase.query("users", null, "id = ?", arrayOf(id), null, null, null).use { c ->
            if (c.moveToFirst()) {
                return User(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    nombre = c.getString(c.getColumnIndexOrThrow("nombre")),
                    email = c.getString(c.getColumnIndexOrThrow("email")),
                    rol = c.getString(c.getColumnIndexOrThrow("rol")),
                    equipo = c.getString(c.getColumnIndexOrThrow("equipo")),
                    activo = c.getInt(c.getColumnIndexOrThrow("activo")) == 1
                )
            }
        }
        return null
    }

    /**
     * Guarda o reemplaza una tasa/indicador económico en la base de datos local.
     */
    fun saveEconomicRate(rate: EconomicRate) {
        val values = ContentValues().apply {
            put("code", rate.code.uppercase())
            put("date", rate.date)
            put("value", rate.value.toPlainString())
            put("source", rate.source)
            put("fetchedAt", rate.fetchedAt)
        }
        writableDatabase.insertWithOnConflict("economic_rates", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Busca la tasa exacta para un código y fecha específica.
     */
    fun getEconomicRate(code: String, date: String): EconomicRate? {
        readableDatabase.query(
            "economic_rates",
            null,
            "code = ? AND date = ?",
            arrayOf(code.uppercase(), date),
            null, null, null
        ).use { c ->
            if (c.moveToFirst()) {
                val valStr = c.getString(c.getColumnIndexOrThrow("value"))
                return EconomicRate(
                    code = c.getString(c.getColumnIndexOrThrow("code")),
                    date = c.getString(c.getColumnIndexOrThrow("date")),
                    value = BigDecimal(valStr),
                    source = c.getString(c.getColumnIndexOrThrow("source")),
                    fetchedAt = c.getLong(c.getColumnIndexOrThrow("fetchedAt"))
                )
            }
        }
        return null
    }

    /**
     * Busca la tasa más reciente registrada para la fecha dada o inmediatamente anterior.
     */
    fun getLatestEconomicRate(code: String, onOrBeforeDate: String? = null): EconomicRate? {
        val selection = if (onOrBeforeDate != null) "code = ? AND date <= ?" else "code = ?"
        val args = if (onOrBeforeDate != null) arrayOf(code.uppercase(), onOrBeforeDate) else arrayOf(code.uppercase())
        readableDatabase.query(
            "economic_rates",
            null,
            selection,
            args,
            null, null,
            "date DESC",
            "1"
        ).use { c ->
            if (c.moveToFirst()) {
                val valStr = c.getString(c.getColumnIndexOrThrow("value"))
                return EconomicRate(
                    code = c.getString(c.getColumnIndexOrThrow("code")),
                    date = c.getString(c.getColumnIndexOrThrow("date")),
                    value = BigDecimal(valStr),
                    source = c.getString(c.getColumnIndexOrThrow("source")),
                    fetchedAt = c.getLong(c.getColumnIndexOrThrow("fetchedAt"))
                )
            }
        }
        return null
    }

    /**
     * Registra de forma atómica (transaccional) un lote de exportación y sus rendiciones asociadas.
     * Si alguna rendición ya existe en export_items, la restricción UNIQUE arrojará una excepción,
     * deshaciendo la transacción por completo y retornando false.
     */
    fun recordExportBatch(record: ExportRecord, reportIds: List<String>): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("id", record.id)
                put("exportCode", record.exportCode)
                put("actor", record.actor)
                put("createdAt", record.createdAt)
                put("mode", record.mode)
                put("reportCount", record.reportCount)
                put("expenseCount", record.expenseCount)
                put("totalClp", record.totalClp)
                put("currencies", record.currencies)
                put("status", record.status)
                put("fileName", record.fileName)
                put("confirmedBy", record.confirmedBy)
                put("confirmedAt", record.confirmedAt)
            }
            db.insertOrThrow("exports", null, cv)

            for (rId in reportIds) {
                val itemCv = ContentValues().apply {
                    put("exportId", record.id)
                    put("reportId", rId)
                }
                db.insertOrThrow("export_items", null, itemCv)
            }

            db.setTransactionSuccessful()
            audit(record.actor, "Lote de exportación ERP registrado: ${record.exportCode} (${record.reportCount} rendiciones)")
            return true
        } catch (_: Exception) {
            return false
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Obtiene el historial completo de lotes de exportación generados.
     */
    fun getExportRecords(): List<ExportRecord> {
        val out = mutableListOf<ExportRecord>()
        readableDatabase.query("exports", null, null, null, null, null, "createdAt DESC")
            .use { c ->
                while (c.moveToNext()) {
                    val expId = c.getString(c.getColumnIndexOrThrow("id")) ?: ""
                    val reportIds = mutableListOf<String>()
                    readableDatabase.query(
                        "export_items",
                        arrayOf("reportId"),
                        "exportId = ?",
                        arrayOf(expId),
                        null, null, null
                    ).use { ic ->
                        while (ic.moveToNext()) {
                            reportIds.add(ic.getString(0) ?: "")
                        }
                    }

                    out.add(
                        ExportRecord(
                            id = expId,
                            exportCode = c.getString(c.getColumnIndexOrThrow("exportCode")) ?: "",
                            actor = c.getString(c.getColumnIndexOrThrow("actor")) ?: "",
                            createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
                            mode = c.getString(c.getColumnIndexOrThrow("mode")) ?: "",
                            reportCount = c.getInt(c.getColumnIndexOrThrow("reportCount")),
                            expenseCount = c.getInt(c.getColumnIndexOrThrow("expenseCount")),
                            totalClp = c.getLong(c.getColumnIndexOrThrow("totalClp")),
                            currencies = c.getString(c.getColumnIndexOrThrow("currencies")) ?: "",
                            status = c.getString(c.getColumnIndexOrThrow("status")) ?: "",
                            fileName = c.getString(c.getColumnIndexOrThrow("fileName")) ?: "",
                            reportIds = reportIds,
                            confirmedBy = c.getString(c.getColumnIndexOrThrow("confirmedBy")) ?: "",
                            confirmedAt = c.getLong(c.getColumnIndexOrThrow("confirmedAt"))
                        )
                    )
                }
            }
        return out
    }

    /**
     * Comprueba si una rendición específica ya fue incluida en alguna exportación.
     */
    fun isReportExported(reportId: String): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM export_items WHERE reportId = ?", arrayOf(reportId))
            .use { return it.moveToFirst() }
    }

    /**
     * Retorna el conjunto de IDs de todas las rendiciones que ya han sido exportadas.
     */
    fun getExportedReportIds(): Set<String> {
        val set = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT DISTINCT reportId FROM export_items", null)
            .use { c ->
                while (c.moveToNext()) {
                    c.getString(0)?.let { set.add(it) }
                }
            }
        return set
    }

    /**
     * Confirms manually that an export batch was imported into ERP.
     */
    fun confirmExportImported(exportId: String, actor: String): Boolean {
        val values = ContentValues().apply {
            put("status", "IMPORTACION_CONFIRMADA")
            put("confirmedBy", actor)
            put("confirmedAt", System.currentTimeMillis())
        }
        val rows = writableDatabase.update("exports", values, "id = ?", arrayOf(exportId))
        if (rows > 0) {
            audit(actor, "Confirmación manual de importación ERP para lote ID: $exportId")
            return true
        }
        return false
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

    fun updateReport(reportId: String, title: String, center: String) {
        require(title.isNotBlank() && center.isNotBlank()) { "Título y centro de costo no pueden estar vacíos" }
        val values = ContentValues().apply {
            put("description", title.trim())
            put("center", center.trim())
        }
        val rows = writableDatabase.update(
            "reports",
            values,
            "id=? AND state=?",
            arrayOf(reportId, "BORRADOR")
        )
        require(rows > 0) { "Solo se pueden editar rendiciones en estado BORRADOR" }
        audit("SISTEMA_EDIT", "Rendición editada: $reportId")
    }

    fun deleteReport(reportId: String, owner: String) {
        val report = reports(owner).firstOrNull { it.id == reportId }
        require(report != null && report.state == "BORRADOR") { "Solo se pueden eliminar rendiciones propias en estado BORRADOR" }

        val expensesList = expenses(reportId)
        for (exp in expensesList) {
            exp.receiptPath.takeIf { it.isNotBlank() }?.let { path ->
                try {
                    File(path).delete()
                } catch (_: Exception) {
                }
            }
        }

        writableDatabase.delete("expenses", "reportId = ?", arrayOf(reportId))
        writableDatabase.delete("reports", "id = ? AND owner = ?", arrayOf(reportId, owner))
        audit(owner, "Rendición eliminada: $reportId")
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

        val convertedAmount = if (currency == "CLP") amount else (amount * rate).toLong()
        val cap = Validations.getCategoryCap(category)
        require(convertedAmount <= cap) { "El monto (${money(convertedAmount)}) supera el tope máximo de ${money(cap)} CLP para la categoría $category" }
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

    fun saveRemoteExpenseLocally(expense: Expense) {
        val localExp = getExpenseById(expense.id)
        val localReceipt = localExp?.receiptPath?.takeIf { it.isNotBlank() && File(it).exists() }

        val cv = ContentValues().apply {
            put("id", expense.id)
            put("reportId", expense.reportId)
            put("owner", expense.owner)
            put("category", expense.category)
            put("amount", expense.amount)
            put("currency", expense.currency)
            put("provider", expense.provider)
            put("expenseDate", expense.expenseDate)
            put("paymentMethod", expense.paymentMethod)
            put("receiptPath", localReceipt ?: expense.receiptPath)
            put("state", expense.state)
            put("syncState", "SINCRONIZADO")
            put("sourceKey", if (expense.sourceKey.isBlank()) null else expense.sourceKey)
            put("rate", expense.rate)
            put("converted", expense.converted)
            put("notes", expense.notes)
        }
        writableDatabase.insertWithOnConflict("expenses", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateExpenseReceiptPathDirectly(expenseId: String, receiptPath: String) {
        val cv = ContentValues().apply {
            put("receiptPath", receiptPath)
        }
        writableDatabase.update("expenses", cv, "id = ?", arrayOf(expenseId))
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
        val cap = Validations.getCategoryCap(category)
        require(converted <= cap) { "El monto (${money(converted)}) supera el tope máximo de ${money(cap)} CLP para la categoría $category" }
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

        val targetExpense = getExpenseById(expenseId)
        if (receiptPath.isBlank()) {
            targetExpense?.receiptPath?.takeIf { it.isNotBlank() }?.let { path ->
                try {
                    File(path).delete()
                } catch (_: Exception) {
                }
            }
        }

        val values = ContentValues().apply {
            put("receiptPath", if (receiptPath.isBlank()) "" else receiptPath)
        }

        val rows = writableDatabase.update(
            "expenses",
            values,
            "id=? AND reportId=?",
            arrayOf(expenseId, report.id)
        )
        require(rows > 0) { "No se encontró el gasto a actualizar" }
        audit(actor, if (receiptPath.isBlank()) "Comprobante eliminado en gasto: $expenseId" else "Comprobante adjuntado/actualizado en gasto: $expenseId")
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

    fun updateReportState(reportId: String, newState: String) {
        writableDatabase.update(
            "reports",
            ContentValues().apply { put("state", newState) },
            "id=?",
            arrayOf(reportId)
        )
        audit("SISTEMA_SYNC", "Estado de rendición actualizado a $newState: $reportId")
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
        audit(actor, "CSV exportado: $count rendiciones")
    }
}
