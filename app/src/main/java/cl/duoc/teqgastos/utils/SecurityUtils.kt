package cl.duoc.teqgastos.utils

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Utilidades de seguridad para la generación de salt y hash seguro de contraseñas mediante PBKDF2.
 */
object SecurityUtils {
    private const val ITERATIONS = 10000
    private const val KEY_LENGTH = 256

    /**
     * Genera un salt aleatorio en formato hexadecimal.
     */
    fun generateSalt(): String {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        return saltBytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Genera el hash de una contraseña usando PBKDF2WithHmacSHA256 y un salt dado.
     */
    fun hashPassword(password: String, salt: String): String {
        val saltBytes = salt.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = PBEKeySpec(password.toCharArray(), saltBytes, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hashBytes = factory.generateSecret(spec).encoded
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Verifica si una contraseña ingresada coincide con el hash guardado usando su salt.
     */
    fun verifyPassword(password: String, salt: String, storedHash: String): Boolean {
        return try {
            val computedHash = hashPassword(password, salt)
            computedHash.equals(storedHash, ignoreCase = true)
        } catch (e: Exception) {
            false
        }
    }
}
