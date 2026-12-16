package cl.duoc.teqgastos.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Calculadora y formateador de conversiones monetarias utilizando BigDecimal para máxima precisión.
 */
object CurrencyConverter {

    /**
     * Convierte un monto original en CLP a la moneda de destino según la tasa dada (valor en CLP por unidad).
     *
     * Regla de conversión:
     * Monto Destino = Monto CLP / Valor Indicador en CLP
     *
     * Precisión:
     * - CLP: 0 decimales
     * - USD: 2 decimales (centavos)
     * - EUR: 2 decimales (centavos)
     * - UF: 4 decimales
     */
    fun convertFromClp(montoClp: Long, tasaClp: BigDecimal, targetCurrency: String): BigDecimal {
        if (targetCurrency.equals("CLP", ignoreCase = true)) {
            return BigDecimal(montoClp)
        }
        require(tasaClp.compareTo(BigDecimal.ZERO) > 0) { "La tasa de cambio debe ser mayor a cero" }

        val scale = when (targetCurrency.uppercase()) {
            "UF" -> 4
            "USD", "EUR" -> 2
            else -> 2
        }

        val bdMonto = BigDecimal(montoClp)
        return bdMonto.divide(tasaClp, scale, RoundingMode.HALF_UP)
    }

    /**
     * Formatea un valor monetario convertido para su despliegue o exportación.
     */
    fun formatAmount(amount: BigDecimal, currency: String): String {
        val symbols = DecimalFormatSymbols(Locale.GERMAN).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }

        return when (currency.uppercase()) {
            "CLP" -> {
                val fmt = DecimalFormat("$#,##0", symbols)
                fmt.format(amount.setScale(0, RoundingMode.HALF_UP)) + " CLP"
            }
            "USD" -> {
                val fmt = DecimalFormat("$#,##0.00", symbols)
                fmt.format(amount.setScale(2, RoundingMode.HALF_UP)) + " USD"
            }
            "EUR" -> {
                val fmt = DecimalFormat("€#,##0.00", symbols)
                fmt.format(amount.setScale(2, RoundingMode.HALF_UP)) + " EUR"
            }
            "UF" -> {
                val fmt = DecimalFormat("#,##0.0000", symbols)
                fmt.format(amount.setScale(4, RoundingMode.HALF_UP)) + " UF"
            }
            else -> "$amount $currency"
        }
    }
}
