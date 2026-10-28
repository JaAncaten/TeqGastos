package cl.duoc.teqgastos.utils

/**
 * Utilidades de validación de entradas de usuario.
 */
object Validations {
    private val DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun isValidDate(dateStr: String): Boolean {
        return dateStr.matches(DATE_REGEX)
    }

    fun isValidAmount(amountStr: String): Boolean {
        val v = amountStr.toLongOrNull()
        return v != null && v > 0
    }
}
