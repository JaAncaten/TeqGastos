package cl.duoc.teqgastos.utils

/**
 * Estructura centralizada para utilidades de validación y límites máximos por categoría (Topes TEQMED SpA).
 */
object Validations {
    private val DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")

    /**
     * Configuración de topes máximos permitidos en CLP por categoría de gasto.
     * Modificables de forma centralizada en este objeto.
     */
    val CATEGORY_CAPS: Map<String, Long> = mapOf(
        "Alimentación" to 40_000L,
        "Combustible" to 100_000L,
        "Alojamiento" to 120_000L,
        "Peaje" to 30_000L,
        "Estacionamiento" to 20_000L,
        "Insumos" to 80_000L,
        "Otros" to 50_000L
    )

    /**
     * Tope por defecto utilizado si una categoría no tiene un límite explícito configurado.
     */
    const val DEFAULT_CAP: Long = 100_000L

    /**
     * Obtiene el tope máximo en CLP para una categoría específica.
     */
    fun getCategoryCap(category: String): Long {
        return CATEGORY_CAPS[category] ?: DEFAULT_CAP
    }

    /**
     * Valida si un monto ingresado en CLP está dentro del rango permitido (1..tope) para la categoría.
     */
    fun isAmountWithinCap(amountClp: Long, category: String): Boolean {
        val cap = getCategoryCap(category)
        return amountClp in 1..cap
    }

    fun isValidDate(dateStr: String): Boolean {
        return dateStr.matches(DATE_REGEX)
    }

    fun isValidAmount(amountStr: String): Boolean {
        val v = amountStr.toLongOrNull()
        return v != null && v > 0
    }
}
