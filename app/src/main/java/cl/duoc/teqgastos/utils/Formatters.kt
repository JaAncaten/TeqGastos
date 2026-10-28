package cl.duoc.teqgastos.utils

import java.util.Locale

/**
 * Funciones utilitarias para formateo de datos y moneda.
 */
fun money(value: Long): String = "$" + String.format(Locale.US, "%,d", value).replace(',', '.')
