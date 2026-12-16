package cl.duoc.teqgastos

import cl.duoc.teqgastos.utils.Validations
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para las utilidades de validación de entradas de usuario (Validations).
 */
class ValidationsTest {

    @Test
    fun testValidDateFormat() {
        assertTrue(Validations.isValidDate("2025-02-28"))
        assertTrue(Validations.isValidDate("2026-10-30"))
        assertTrue(Validations.isValidDate("2024-01-01"))
    }

    @Test
    fun testInvalidDateFormat() {
        assertFalse(Validations.isValidDate("28/02/2025"))
        assertFalse(Validations.isValidDate("2025-2-28"))
        assertFalse(Validations.isValidDate("28-02-2025"))
        assertFalse(Validations.isValidDate("20250228"))
        assertFalse(Validations.isValidDate("invalid-date"))
        assertFalse(Validations.isValidDate(""))
    }

    @Test
    fun testValidAmountString() {
        assertTrue(Validations.isValidAmount("70000"))
        assertTrue(Validations.isValidAmount("1"))
        assertTrue(Validations.isValidAmount("1000000"))
    }

    @Test
    fun testInvalidAmountString() {
        assertFalse(Validations.isValidAmount("0"))
        assertFalse(Validations.isValidAmount("-5000"))
        assertFalse(Validations.isValidAmount("abc"))
        assertFalse(Validations.isValidAmount("70.000"))
        assertFalse(Validations.isValidAmount("12,50"))
        assertFalse(Validations.isValidAmount(""))
    }

    @Test
    fun testCategoryCapBoundaryLimits() {
        // Combustible tope: 100.000 CLP
        assertTrue(Validations.isAmountWithinCap(1L, "Combustible"))
        assertTrue(Validations.isAmountWithinCap(100000L, "Combustible"))
        assertFalse(Validations.isAmountWithinCap(100001L, "Combustible"))

        // Peaje tope: 30.000 CLP
        assertTrue(Validations.isAmountWithinCap(30000L, "Peaje"))
        assertFalse(Validations.isAmountWithinCap(30001L, "Peaje"))
    }
}
