package cl.duoc.teqgastos

import cl.duoc.teqgastos.utils.Validations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para la validación centralizada de topes máximos por categoría.
 */
class CategoryCapTest {

    @Test
    fun testAmountUnderCapIsValid() {
        val category = "Alimentación" // Tope: 40.000 CLP
        val amount = 25000L

        assertTrue(Validations.isAmountWithinCap(amount, category))
    }

    @Test
    fun testAmountExactlyAtCapIsValid() {
        val category = "Alimentación" // Tope: 40.000 CLP
        val amount = 40000L

        assertTrue(Validations.isAmountWithinCap(amount, category))
    }

    @Test
    fun testAmountOverCapIsInvalid() {
        val category = "Alimentación" // Tope: 40.000 CLP
        val amount = 40001L

        assertFalse(Validations.isAmountWithinCap(amount, category))
    }

    @Test
    fun testCategoryWithoutExplicitConfigUsesDefaultCap() {
        val unconfiguredCategory = "CategoríaEspecial"
        val expectedCap = Validations.DEFAULT_CAP // 100.000 CLP

        assertEquals(expectedCap, Validations.getCategoryCap(unconfiguredCategory))
        assertTrue(Validations.isAmountWithinCap(100000L, unconfiguredCategory))
        assertFalse(Validations.isAmountWithinCap(100001L, unconfiguredCategory))
    }

    @Test
    fun testZeroOrNegativeAmountIsInvalid() {
        val category = "Combustible"

        assertFalse(Validations.isAmountWithinCap(0L, category))
        assertFalse(Validations.isAmountWithinCap(-5000L, category))
    }

    @Test
    fun testSpecificCategoryCapValues() {
        assertEquals(40000L, Validations.getCategoryCap("Alimentación"))
        assertEquals(100000L, Validations.getCategoryCap("Combustible"))
        assertEquals(120000L, Validations.getCategoryCap("Alojamiento"))
        assertEquals(30000L, Validations.getCategoryCap("Peaje"))
        assertEquals(20000L, Validations.getCategoryCap("Estacionamiento"))
        assertEquals(80000L, Validations.getCategoryCap("Insumos"))
        assertEquals(50000L, Validations.getCategoryCap("Otros"))
    }
}
