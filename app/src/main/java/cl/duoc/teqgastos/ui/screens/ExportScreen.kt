package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.utils.CurrencyConverter
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pantalla 8: Exportar al ERP con Selección Multimoneda (Exclusivo Finanzas).
 */
@Composable
fun ExportScreen(
    approvedReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    selectedCurrencies: Set<String>,
    onToggleCurrency: (String) -> Unit,
    ratesMap: Map<String, EconomicRate>,
    isFetchingRates: Boolean,
    missingRatesWarning: List<String>,
    onFetchRates: () -> Unit,
    onDismissWarning: () -> Unit,
    onLogExport: (Int) -> Unit,
    setNotice: (String) -> Unit
) {
    val context = LocalContext.current

    // Estado local para la selección individual de rendiciones a incluir
    var selectedReportIds by remember(approvedReports) {
        mutableStateOf(approvedReports.map { it.id }.toSet())
    }

    var exportClpOnlyFallback by remember { mutableStateOf(false) }

    val reportsToExport = approvedReports.filter { it.id in selectedReportIds }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csvText = buildCsvContent(
                    approvedReports = reportsToExport,
                    getExpensesForReport = getExpensesForReport,
                    selectedCurrencies = selectedCurrencies,
                    ratesMap = ratesMap,
                    exportClpOnly = exportClpOnlyFallback
                )

                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(csvText)
                } ?: error("No se pudo escribir en el archivo seleccionado")

                onLogExport(reportsToExport.size)
                setNotice("✓ Archivo CSV para ERP generado exitosamente con ${reportsToExport.size} rendición(es)")
                exportClpOnlyFallback = false
            } catch (e: Exception) {
                setNotice(e.message ?: "Error al generar archivo CSV para ERP")
            }
        }
    }

    // Modal de advertencia cuando faltan cotizaciones requeridas
    if (missingRatesWarning.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissWarning,
            title = { Text("Cotizaciones no disponibles", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No se encontraron cotizaciones reales para las siguientes fechas/monedas:")
                    missingRatesWarning.forEach { missing ->
                        Text("• $missing", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                    Text("Para garantizar la precisión contable del ERP, no se generarán valores cero o ficticios. ¿Desea cancelar o exportar únicamente los montos originales en CLP?")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        exportClpOnlyFallback = true
                        onDismissWarning()
                        launcher.launch("teqgastos_erp_export_clp.csv")
                    }
                ) {
                    Text("Exportar solo en CLP")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDismissWarning) {
                    Text("Cancelar y reintentar")
                }
            }
        )
    }

    val availableCurrencyOptions = listOf(
        "CLP" to "Peso Chileno (CLP - Moneda Base Obligatoria)",
        "USD" to "Dólar Estadounidense (USD)",
        "UF" to "Unidad de Fomento (UF)",
        "EUR" to "Euro (EUR)"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Exportar al ERP",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        if (approvedReports.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("ℹ️ Sin rendiciones aprobadas finalmente", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Para exportar datos al ERP, primero debe existir al menos una rendición con aprobación final de Finanzas.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Text(
                text = "${approvedReports.size} rendición(es) con aprobación final de Finanzas lista(s) para exportar al ERP.",
                style = MaterialTheme.typography.bodyMedium
            )

            // Sección 1: Selección Individual de Rendiciones
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Rendiciones aprobadas a exportar (${selectedReportIds.size}/${approvedReports.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { selectedReportIds = approvedReports.map { it.id }.toSet() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("✓ Seleccionar todas", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { selectedReportIds = emptySet() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("✗ Desmarcar todas", fontSize = 12.sp)
                        }
                    }

                    approvedReports.forEach { report ->
                        val isChecked = selectedReportIds.contains(report.id)
                        val expList = getExpensesForReport(report.id)
                        val sumClp = expList.sumOf { it.converted }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedReportIds = if (checked) {
                                        selectedReportIds + report.id
                                    } else {
                                        selectedReportIds - report.id
                                    }
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = report.description,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Técnico: ${report.owner} · ${report.center} · ${CurrencyConverter.formatAmount(BigDecimal(sumClp), "CLP")}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Sección 2: Monedas para exportación al ERP (Módulos requeridos)
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Monedas para exportación al ERP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Seleccione una o varias monedas para incluir sus equivalencias en el archivo CSV:",
                        style = MaterialTheme.typography.bodySmall
                    )

                    availableCurrencyOptions.forEach { (code, label) ->
                        val isChecked = selectedCurrencies.contains(code)
                        val isClp = code == "CLP"

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { onToggleCurrency(code) },
                                enabled = !isClp // CLP siempre es obligatorio
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isClp) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Sección 3: Indicadores Económicos Oficiales (mindicador.cl)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Indicadores económicos oficiales",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Obtiene cotizaciones reales verificables desde la API pública de mindicador.cl.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Button(
                        onClick = { onFetchRates() },
                        enabled = !isFetchingRates && reportsToExport.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isFetchingRates) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Consultando API mindicador.cl...")
                        } else {
                            Text("🔄 Consultar / Actualizar Indicadores", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (ratesMap.isNotEmpty()) {
                        Text(
                            text = "Tasas registradas para la exportación:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        ratesMap.values.distinctBy { "${it.code}_${it.date}" }.forEach { rate ->
                            if (rate.code != "CLP") {
                                Text(
                                    text = "• ${rate.code}: $ ${rate.value} CLP (Fecha: ${rate.date} · Fuente: ${rate.source})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Sección 4: Vista Previa antes de Exportar
            if (reportsToExport.isNotEmpty()) {
                val allExpensesToExport = reportsToExport.flatMap { getExpensesForReport(it.id) }
                val totalClp = allExpensesToExport.sumOf { it.converted }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Vista previa antes de exportar al ERP",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text("• Rendiciones a exportar: ${reportsToExport.size}")
                        Text("• Cantidad total de gastos: ${allExpensesToExport.size} ítem(s)")
                        Text("• Total original en CLP: ${CurrencyConverter.formatAmount(BigDecimal(totalClp), "CLP")}", fontWeight = FontWeight.Bold)
                        Text("• Monedas seleccionadas: ${selectedCurrencies.joinToString(", ")}")

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        selectedCurrencies.filter { it != "CLP" }.forEach { curr ->
                            var convertedTotal = BigDecimal.ZERO
                            var validCount = 0
                            allExpensesToExport.forEach { exp ->
                                val rateObj = ratesMap["${curr}_${exp.expenseDate}"]
                                    ?: ratesMap.values.firstOrNull { it.code == curr && it.date <= exp.expenseDate }
                                    ?: ratesMap.values.firstOrNull { it.code == curr }

                                if (rateObj != null && rateObj.value > BigDecimal.ZERO) {
                                    val valBD = CurrencyConverter.convertFromClp(exp.converted, rateObj.value, curr)
                                    convertedTotal = convertedTotal.add(valBD)
                                    validCount++
                                }
                            }
                            if (validCount > 0) {
                                Text("• Equivalente estimado en $curr: ${CurrencyConverter.formatAmount(convertedTotal, curr)}")
                            } else {
                                Text("• $curr: Pendiente de consulta de tasa en la API", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (reportsToExport.isEmpty()) {
                        setNotice("Seleccione al menos una rendición para exportar al ERP")
                        return@Button
                    }
                    if (selectedCurrencies.isEmpty()) {
                        setNotice("Seleccione al menos una moneda para la exportación")
                        return@Button
                    }
                    exportClpOnlyFallback = false
                    launcher.launch("teqgastos_erp_export.csv")
                },
                enabled = reportsToExport.isNotEmpty() && selectedCurrencies.isNotEmpty() && !isFetchingRates,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("📄 Exportar al ERP (CSV Prototipo)", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

/**
 * Construye el contenido estructurado del CSV provisional para importación ERP.
 * Incluye 1 sola fila por gasto (sin duplicar operaciones contables) con los campos formateados numéricamente.
 */
fun buildCsvContent(
    approvedReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    selectedCurrencies: Set<String>,
    ratesMap: Map<String, EconomicRate>,
    exportClpOnly: Boolean = false
): String {
    val includeUsd = !exportClpOnly && selectedCurrencies.contains("USD")
    val includeUf = !exportClpOnly && selectedCurrencies.contains("UF")
    val includeEur = !exportClpOnly && selectedCurrencies.contains("EUR")

    return buildString {
        // Encabezado del CSV para ERP
        val headers = mutableListOf(
            "rendicion_id",
            "gasto_id",
            "tecnico",
            "fecha_gasto",
            "categoria",
            "proveedor",
            "centro_costo",
            "medio_pago",
            "monto_original_clp",
            "moneda_original",
            "estado_aprobacion"
        )

        if (includeUsd) {
            headers.add("valor_usd")
            headers.add("tasa_usd")
            headers.add("fecha_tasa_usd")
        }
        if (includeUf) {
            headers.add("valor_uf")
            headers.add("tasa_uf")
            headers.add("fecha_tasa_uf")
        }
        if (includeEur) {
            headers.add("valor_eur")
            headers.add("tasa_eur")
            headers.add("fecha_tasa_eur")
        }

        headers.add("fuente_indicador")

        append(headers.joinToString(";"))
        append("\n")

        var sumClp = 0L
        var sumUsd = BigDecimal.ZERO
        var sumUf = BigDecimal.ZERO
        var sumEur = BigDecimal.ZERO

        approvedReports.forEach { r ->
            val expenses = getExpensesForReport(r.id)
            expenses.forEach { e ->
                val row = mutableListOf(
                    r.id,
                    e.id,
                    r.owner,
                    e.expenseDate,
                    e.category,
                    e.provider,
                    r.center,
                    e.paymentMethod,
                    e.converted.toString(),
                    e.currency,
                    r.state
                )

                sumClp += e.converted

                // Conversión USD
                if (includeUsd) {
                    val rateUsd = ratesMap["USD_${e.expenseDate}"]
                        ?: ratesMap.values.firstOrNull { it.code == "USD" && it.date <= e.expenseDate }
                        ?: ratesMap.values.firstOrNull { it.code == "USD" }

                    if (rateUsd != null && rateUsd.value > BigDecimal.ZERO) {
                        val valUsd = CurrencyConverter.convertFromClp(e.converted, rateUsd.value, "USD")
                        sumUsd = sumUsd.add(valUsd)
                        row.add(valUsd.setScale(2, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateUsd.value.setScale(2, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateUsd.date)
                    } else {
                        row.add("SIN_COTIZACION")
                        row.add("N/A")
                        row.add("N/A")
                    }
                }

                // Conversión UF
                if (includeUf) {
                    val rateUf = ratesMap["UF_${e.expenseDate}"]
                        ?: ratesMap.values.firstOrNull { it.code == "UF" && it.date <= e.expenseDate }
                        ?: ratesMap.values.firstOrNull { it.code == "UF" }

                    if (rateUf != null && rateUf.value > BigDecimal.ZERO) {
                        val valUf = CurrencyConverter.convertFromClp(e.converted, rateUf.value, "UF")
                        sumUf = sumUf.add(valUf)
                        row.add(valUf.setScale(4, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateUf.value.setScale(2, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateUf.date)
                    } else {
                        row.add("SIN_COTIZACION")
                        row.add("N/A")
                        row.add("N/A")
                    }
                }

                // Conversión EUR
                if (includeEur) {
                    val rateEur = ratesMap["EUR_${e.expenseDate}"]
                        ?: ratesMap.values.firstOrNull { it.code == "EUR" && it.date <= e.expenseDate }
                        ?: ratesMap.values.firstOrNull { it.code == "EUR" }

                    if (rateEur != null && rateEur.value > BigDecimal.ZERO) {
                        val valEur = CurrencyConverter.convertFromClp(e.converted, rateEur.value, "EUR")
                        sumEur = sumEur.add(valEur)
                        row.add(valEur.setScale(2, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateEur.value.setScale(2, RoundingMode.HALF_UP).toPlainString())
                        row.add(rateEur.date)
                    } else {
                        row.add("SIN_COTIZACION")
                        row.add("N/A")
                        row.add("N/A")
                    }
                }

                row.add("mindicador.cl")

                append(row.joinToString(";") { it.replace(";", " ").replace("\n", " ") })
                append("\n")
            }
        }

        // Fila de TOTALES
        val totalRow = mutableListOf(
            "TOTALES", "", "", "", "", "", "", "", sumClp.toString(), "CLP", "ACUMULADO"
        )

        if (includeUsd) {
            totalRow.add(sumUsd.setScale(2, RoundingMode.HALF_UP).toPlainString())
            totalRow.add("")
            totalRow.add("")
        }
        if (includeUf) {
            totalRow.add(sumUf.setScale(4, RoundingMode.HALF_UP).toPlainString())
            totalRow.add("")
            totalRow.add("")
        }
        if (includeEur) {
            totalRow.add(sumEur.setScale(2, RoundingMode.HALF_UP).toPlainString())
            totalRow.add("")
            totalRow.add("")
        }

        totalRow.add("mindicador.cl")

        append(totalRow.joinToString(";"))
        append("\n\n")

        // Pie de página con notas informativas del contrato de intercambio
        append("# NOTAS DEL ARCHIVO PROVISIONAL DE EXPORTACION AL ERP:\n")
        append("# 1. Este archivo contiene 1 sola fila por gasto contable para evitar duplicación de movimientos.\n")
        append("# 2. Los montos originales se mantienen intactos en CLP como valor de referencia base.\n")
        ratesMap.values.distinctBy { "${it.code}_${it.date}" }.forEach { rate ->
            append("# Indicador ${rate.code}: 1 ${rate.code} = ${rate.value} CLP (Fecha tasa: ${rate.date}, Fuente: ${rate.source})\n")
        }
    }
}
