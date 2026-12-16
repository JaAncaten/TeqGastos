package cl.duoc.teqgastos

import cl.duoc.teqgastos.utils.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para las utilidades de criptografía y hashing PBKDF2 (SecurityUtils).
 */
class SecurityUtilsTest {

    @Test
    fun testGenerateSaltLengthAndFormat() {
        val salt = SecurityUtils.generateSalt()

        assertNotNull(salt)
        // 16 bytes representados en hexadecimal equivalen exactamente a 32 caracteres Hex
        assertEquals(32, salt.length)
        assertTrue(salt.matches(Regex("^[0-9a-f]{32}$")))
    }

    @Test
    fun testTwoGeneratedSaltsAreDifferent() {
        val salt1 = SecurityUtils.generateSalt()
        val salt2 = SecurityUtils.generateSalt()

        assertNotEquals(salt1, salt2)
    }

    @Test
    fun testHashPasswordConsistency() {
        val password = "PruebaPassword123!"
        val salt = SecurityUtils.generateSalt()

        val hash1 = SecurityUtils.hashPassword(password, salt)
        val hash2 = SecurityUtils.hashPassword(password, salt)

        assertNotNull(hash1)
        assertTrue(hash1.isNotBlank())
        // El mismo password con el mismo salt debe producir idéntico hash PBKDF2
        assertEquals(hash1, hash2)
    }

    @Test
    fun testDifferentPasswordsProduceDifferentHashes() {
        val salt = SecurityUtils.generateSalt()
        val hash1 = SecurityUtils.hashPassword("PasswordUno123!", salt)
        val hash2 = SecurityUtils.hashPassword("PasswordDos123!", salt)

        assertNotEquals(hash1, hash2)
    }

    @Test
    fun testSamePasswordWithDifferentSaltsProducesDifferentHashes() {
        val password = "PasswordComun123!"
        val salt1 = SecurityUtils.generateSalt()
        val salt2 = SecurityUtils.generateSalt()

        val hash1 = SecurityUtils.hashPassword(password, salt1)
        val hash2 = SecurityUtils.hashPassword(password, salt2)

        assertNotEquals(hash1, hash2)
    }

    @Test
    fun testVerifyPasswordCorrect() {
        val password = "TecnicoPassword123!"
        val salt = SecurityUtils.generateSalt()
        val storedHash = SecurityUtils.hashPassword(password, salt)

        val isValid = SecurityUtils.verifyPassword(password, salt, storedHash)

        assertTrue(isValid)
    }

    @Test
    fun testVerifyPasswordIncorrect() {
        val passwordCorrect = "PasswordCorrecta123!"
        val passwordWrong = "PasswordErronea123!"
        val salt = SecurityUtils.generateSalt()
        val storedHash = SecurityUtils.hashPassword(passwordCorrect, salt)

        val isValid = SecurityUtils.verifyPassword(passwordWrong, salt, storedHash)

        assertFalse(isValid)
    }

    @Test
    fun testVerifyPasswordFailsWithWrongSalt() {
        val password = "MiPasswordUnica!"
        val salt1 = SecurityUtils.generateSalt()
        val salt2 = SecurityUtils.generateSalt()

        val storedHashWithSalt1 = SecurityUtils.hashPassword(password, salt1)

        // Verificar usando la misma contraseña pero un salt equivocado debe fallar
        val isValid = SecurityUtils.verifyPassword(password, salt2, storedHashWithSalt1)

        assertFalse(isValid)
    }

    @Test
    fun testVerifyPasswordHandlesInvalidSaltGracefully() {
        val isValid = SecurityUtils.verifyPassword("password", "invalid_salt", "invalid_hash")

        assertFalse(isValid)
    }
}
