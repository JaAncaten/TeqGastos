package cl.duoc.teqgastos

import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.screens.buildCsvContent
import cl.duoc.teqgastos.utils.CurrencyConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * Pruebas unitarias para los cálculos de conversión monetaria, redondeos y generación de informes CSV para el ERP.
 */
class CurrencyConverterTest {

    @Test
    fun testConvertClpToUsdWithRounding() {
        val montoClp = 70000L
        val tasaUsd = BigDecimal("950.25")

        val resultado = CurrencyConverter.convertFromClp(montoClp, tasaUsd, "USD")

        // 70000 / 950.25 = 73.66482... -> Redondeado HALF_UP a 2 decimales = 73.66
        assertEquals(BigDecimal("73.66"), resultado)
    }

    @Test
    fun testConvertClpToUfWithFourDecimals() {
        val montoClp = 70000L
        val tasaUf = BigDecimal("38200.50")

        val resultado = CurrencyConverter.convertFromClp(montoClp, tasaUf, "UF")

        // 70000 / 38200.50 = 1.832436... -> Redondeado HALF_UP a 4 decimales = 1.8324
        assertEquals(BigDecimal("1.8324"), resultado)
    }

    @Test
    fun testConvertClpToEur() {
        val montoClp = 70000L
        val tasaEur = BigDecimal("1020.10")

        val resultado = CurrencyConverter.convertFromClp(montoClp, tasaEur, "EUR")

        // 70000 / 1020.10 = 68.6207... -> Redondeado HALF_UP a 2 decimales = 68.62
        assertEquals(BigDecimal("68.62"), resultado)
    }

    @Test
    fun testFormatAmountOutputs() {
        val usdBD = BigDecimal("73.66")
        val ufBD = BigDecimal("1.8324")

        val usdFormatted = CurrencyConverter.formatAmount(usdBD, "USD")
        val ufFormatted = CurrencyConverter.formatAmount(ufBD, "UF")

        assertTrue(usdFormatted.contains("USD"))
        assertTrue(ufFormatted.contains("UF"))
        assertTrue(usdFormatted.contains("73,66") || usdFormatted.contains("73.66"))
        assertTrue(ufFormatted.contains("1,8324") || ufFormatted.contains("1.8324"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testZeroRateThrowsException() {
        CurrencyConverter.convertFromClp(70000L, BigDecimal.ZERO, "USD")
    }

    @Test
    fun testBuildCsvContentWithMultipleCurrenciesForErp() {
        val sampleReport = Report(
            id = "rep1",
            owner = "tec1",
            description = "Rendición Terreno",
            center = "S1",
            state = "APROBADO_FINANZAS",
            createdAt = System.currentTimeMillis()
        )

        val sampleExpenses = listOf(
            Expense(
                id = "exp1",
                reportId = "rep1",
                owner = "tec1",
                category = "Combustible",
                amount = 70000L,
                currency = "CLP",
                provider = "Copec",
                expenseDate = "2025-02-28",
                paymentMethod = "DINERO_PROPIO",
                receiptPath = "receipt1.jpg",
                state = "BORRADOR",
                syncState = "PENDIENTE",
                rate = 1.0,
                converted = 70000L,
                notes = "Carga de combustible"
            )
        )

        val ratesMap = mapOf(
            "USD_2025-02-28" to EconomicRate("USD", "2025-02-28", BigDecimal("950.25")),
            "UF_2025-02-28" to EconomicRate("UF", "2025-02-28", BigDecimal("38200.50"))
        )

        val selectedCurrencies = setOf("CLP", "USD", "UF")

        val csv = buildCsvContent(
            approvedReports = listOf(sampleReport),
            getExpensesForReport = { sampleExpenses },
            selectedCurrencies = selectedCurrencies,
            ratesMap = ratesMap
        )

        assertTrue(csv.contains("monto_original_clp"))
        assertTrue(csv.contains("valor_usd"))
        assertTrue(csv.contains("valor_uf"))
        assertTrue(csv.contains("70000"))
        assertTrue(csv.contains("73.66"))
        assertTrue(csv.contains("1.8324"))
        assertTrue(csv.contains("Copec"))
        assertTrue(csv.contains("TOTALES"))
    }

    @Test
    fun testBuildCsvContentWithMissingRateShowsSinCotizacion() {
        val sampleReport = Report("rep1", "tec1", "Rendición Test", "S1", "APROBADO_FINANZAS", System.currentTimeMillis())
        val sampleExpenses = listOf(
            Expense("exp1", "rep1", "tec1", "Peaje", 5000L, "CLP", "Autopista", "2025-02-28", "DINERO_PROPIO", "rcpt.jpg", "BORRADOR", "PENDIENTE", "", 1.0, 5000L, "")
        )

        // Sin tasa para EUR
        val ratesMap = emptyMap<String, EconomicRate>()
        val selectedCurrencies = setOf("CLP", "EUR")

        val csv = buildCsvContent(
            approvedReports = listOf(sampleReport),
            getExpensesForReport = { sampleExpenses },
            selectedCurrencies = selectedCurrencies,
            ratesMap = ratesMap
        )

        assertTrue(csv.contains("SIN_COTIZACION"))
        assertFalse(csv.contains("€0.00 EUR"))
    }
}
