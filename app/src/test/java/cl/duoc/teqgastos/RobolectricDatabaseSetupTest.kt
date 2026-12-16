package cl.duoc.teqgastos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import cl.duoc.teqgastos.data.local.TeqDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Prueba de configuración e inicialización de Robolectric para la ejecución aislada de SQLite local.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RobolectricDatabaseSetupTest {

    private lateinit var context: Context
    private lateinit var db: TeqDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Asegura el aislamiento borrando cualquier base de datos previa antes de cada prueba
        context.deleteDatabase(TeqDatabase.DATABASE_NAME)
        db = TeqDatabase(context)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TeqDatabase.DATABASE_NAME)
    }

    @Test
    fun testRobolectricDatabaseInitializationAndTablesCreated() {
        assertNotNull(db)

        val sqliteDb = db.writableDatabase
        assertTrue(sqliteDb.isOpen)

        // Consultar tablas creadas en sqlite_master
        val cursor = sqliteDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null)
        val tables = mutableSetOf<String>()
        cursor.use {
            while (it.moveToNext()) {
                tables.add(it.getString(0))
            }
        }

        // Verificar la existencia de las 8 tablas requeridas por la aplicación
        val expectedTables = listOf("reports", "expenses", "audits", "payments", "users", "economic_rates", "exports", "export_items")
        expectedTables.forEach { tableName ->
            assertTrue("La tabla $tableName debe existir en SQLite", tables.contains(tableName))
        }

        assertEquals(TeqDatabase.DATABASE_VERSION, sqliteDb.version)
    }
}
