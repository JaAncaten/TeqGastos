package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.EconomicRate
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.ExportRecord
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.components.ChoiceDropdown
import cl.duoc.teqgastos.ui.components.StatusChip
import cl.duoc.teqgastos.utils.CurrencyConverter
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla 8: Módulo "Exportar al ERP" con 3 Secciones:
 * 1. Modalidad A: Exportación Normal por Lotes.
 * 2. Modalidad B: Exportación Personalizada (Buscador y Filtros).
 * 3. Historial de Exportaciones (Confirmación Manual de Importación al ERP).
 */
@Composable
fun ExportScreen(
    allReports: List<Report>,
    approvedReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    selectedCurrencies: Set<String>,
    onToggleCurrency: (String) -> Unit,
    ratesMap: Map<String, EconomicRate>,
    isFetchingRates: Boolean,
    missingRatesWarning: List<String>,
    onFetchRates: (List<Report>) -> Unit,
    onDismissWarning: () -> Unit,
    exportedReportIds: Set<String>,
    exportHistoryRecords: List<ExportRecord>,
    onRecordExportBatch: (mode: String, reportsToExport: List<Report>, fileName: String) -> Boolean,
    onConfirmExportImported: (exportId: String) -> Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    setNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // Modalidad A: Filtro de período
    var normalPeriodFilter by remember { mutableStateOf("TODAS_PENDIENTES") } // TODAS_PENDIENTES, ESTA_SEMANA, ESTE_MES, PERSONALIZADO
    var normalStartDate by remember { mutableStateOf("") }
    var normalEndDate by remember { mutableStateOf("") }

    // Modalidad B: Filtros de búsqueda dinámica
    var customSearchQuery by remember { mutableStateOf("") }
    var customFilterCenter by remember { mutableStateOf("TODOS") }
    var customFilterExportStatus by remember { mutableStateOf("PENDIENTES") } // PENDIENTES, YA_EXPORTADAS, TODAS
    var customSelectedReportIds by remember { mutableStateOf(setOf<String>()) }

    var exportClpOnlyFallback by remember { mutableStateOf(false) }
    var pendingExportReports by remember { mutableStateOf<List<Report>>(emptyList()) }
    var pendingExportMode by remember { mutableStateOf("NORMAL_LOTE") }

    // Estado para confirmación manual de importación al ERP
    var exportToConfirm by remember { mutableStateOf<ExportRecord?>(null) }

    // Launcher para guardar archivo CSV mediante el Selector de Documentos de Android
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csvText = buildCsvContent(
                    approvedReports = pendingExportReports,
                    getExpensesForReport = getExpensesForReport,
                    selectedCurrencies = selectedCurrencies,
                    ratesMap = ratesMap,
                    exportClpOnly = exportClpOnlyFallback
                )

                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(csvText)
                } ?: error("No se pudo escribir en el archivo de destino")

                val fileName = uri.lastPathSegment ?: "teqgastos_erp_export.csv"
                val recorded = onRecordExportBatch(pendingExportMode, pendingExportReports, fileName)

                if (!recorded) {
                    setNotice("⚠️ Se generó el CSV pero ocurrió un error al registrar el lote en SQLite.")
                }

                exportClpOnlyFallback = false
                pendingExportReports = emptyList()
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

    // Modal de confirmación manual de importación al ERP
    if (exportToConfirm != null) {
        val expRecord = exportToConfirm!!
        AlertDialog(
            onDismissRequest = { exportToConfirm = null },
            title = { Text("Confirmar Importación al ERP", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lote seleccionado: ${expRecord.exportCode}")
                    Text("Rendiciones incluidas: ${expRecord.reportCount}")
                    Text("Monto total: ${CurrencyConverter.formatAmount(BigDecimal(expRecord.totalClp), "CLP")}")
                    Text("Esta acción registra manualmente que el archivo CSV fue procesado exitosamente en el sistema contable ERP. ¿Desea confirmar?")
                }
            },
            confirmButton = {
                Button(onClick = {
                    onConfirmExportImported(expRecord.id)
                    exportToConfirm = null
                }) {
                    Text("Confirmar Importación")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { exportToConfirm = null }) {
                    Text("Cancelar")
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Exportar al ERP",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Pestañas de Navegación del Módulo
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                text = { Text("Lotes Normales", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                text = { Text("Personalizada", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                text = { Text("Historial", fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal) }
            )
        }

        when (selectedTab) {
            // =========================================================================
            // PESTAÑA 0: MODALIDAD A - EXPORTACIÓN NORMAL POR LOTES
            // =========================================================================
            0 -> {
                val now = System.currentTimeMillis()
                val oneWeekMs = 7 * 24 * 60 * 60 * 1000L
                val oneMonthMs = 30 * 24 * 60 * 60 * 1000L

                // Filtrar rendiciones aprobadas que NO hayan sido exportadas previamente
                val pendingForBatch = approvedReports.filter { r ->
                    if (r.id in exportedReportIds) return@filter false
                    val reportDateStr = try { dateFormat.format(Date(r.createdAt)) } catch (_: Exception) { "" }

                    when (normalPeriodFilter) {
                        "ESTA_SEMANA" -> (now - r.createdAt) <= oneWeekMs
                        "ESTE_MES" -> (now - r.createdAt) <= oneMonthMs
                        "PERSONALIZADO" -> {
                            val matchesStart = normalStartDate.isBlank() || reportDateStr >= normalStartDate.trim()
                            val matchesEnd = normalEndDate.isBlank() || reportDateStr <= normalEndDate.trim()
                            matchesStart && matchesEnd
                        }
                        else -> true // "TODAS_PENDIENTES"
                    }
                }

                val allBatchExpenses = pendingForBatch.flatMap { getExpensesForReport(it.id) }
                val totalBatchClp = allBatchExpenses.sumOf { it.converted }

                var showIncludedReports by remember { mutableStateOf(false) }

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
                            text = "Modalidad A: Exportación Normal por Lotes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Reúne automáticamente las rendiciones aprobadas con aprobación final de Finanzas que aún no se hayan exportado.",
                            style = MaterialTheme.typography.bodySmall
                        )

                        ChoiceDropdown(
                            label = "Filtrar por período de rendición",
                            selected = when (normalPeriodFilter) {
                                "ESTA_SEMANA" -> "Esta semana"
                                "ESTE_MES" -> "Este mes"
                                "PERSONALIZADO" -> "Rango personalizado de fechas"
                                else -> "Todas las pendientes sin exportar"
                            },
                            options = listOf("Todas las pendientes sin exportar", "Esta semana", "Este mes", "Rango personalizado de fechas"),
                            onValue = { label ->
                                normalPeriodFilter = when (label) {
                                    "Esta semana" -> "ESTA_SEMANA"
                                    "Este mes" -> "ESTE_MES"
                                    "Rango personalizado de fechas" -> "PERSONALIZADO"
                                    else -> "TODAS_PENDIENTES"
                                }
                            }
                        )

                        if (normalPeriodFilter == "PERSONALIZADO") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = normalStartDate,
                                    onValueChange = { normalStartDate = it },
                                    label = { Text("Fecha Inicio (AAAA-MM-DD)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = normalEndDate,
                                    onValueChange = { normalEndDate = it },
                                    label = { Text("Fecha Fin (AAAA-MM-DD)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("• Rendiciones pendientes en el lote: ${pendingForBatch.size}", fontWeight = FontWeight.Bold)
                        Text("• Gastos totales incluidos: ${allBatchExpenses.size} ítem(s)")
                        Text("• Monto total a exportar: ${CurrencyConverter.formatAmount(BigDecimal(totalBatchClp), "CLP")}", fontWeight = FontWeight.Bold)

                        if (pendingForBatch.isNotEmpty()) {
                            TextButton(onClick = { showIncludedReports = !showIncludedReports }) {
                                Text(if (showIncludedReports) "▲ Ocultar rendiciones del lote" else "▼ Ver rendiciones incluidas (${pendingForBatch.size})")
                            }

                            AnimatedVisibility(visible = showIncludedReports) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pendingForBatch.forEach { rep ->
                                        val sumClp = getExpensesForReport(rep.id).sumOf { it.converted }
                                        Text(
                                            text = "• ${rep.description} (${rep.owner} · ${rep.center}) — ${CurrencyConverter.formatAmount(BigDecimal(sumClp), "CLP")}",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Monedas para exportación
                Card(modifier = Modifier.fillMaxWidth()) {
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
                                    enabled = !isClp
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

                // Consulta de Indicadores Económicos
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Indicadores económicos oficiales", fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { onFetchRates(pendingForBatch) },
                            enabled = !isFetchingRates && pendingForBatch.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isFetchingRates) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Consultando API mindicador.cl...")
                            } else {
                                Text("🔄 Consultar / Actualizar Indicadores", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (ratesMap.isNotEmpty()) {
                            ratesMap.values.distinctBy { "${it.code}_${it.date}" }.forEach { rate ->
                                if (rate.code != "CLP") {
                                    Text("• ${rate.code}: $ ${rate.value} CLP (Fecha: ${rate.date} · ${rate.source})", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (pendingForBatch.isEmpty()) {
                            setNotice("No hay rendiciones pendientes en este lote para exportar")
                            return@Button
                        }
                        pendingExportReports = pendingForBatch
                        pendingExportMode = "NORMAL_LOTE"
                        exportClpOnlyFallback = false
                        launcher.launch("teqgastos_lote_erp_${System.currentTimeMillis()}.csv")
                    },
                    enabled = pendingForBatch.isNotEmpty() && selectedCurrencies.isNotEmpty() && !isFetchingRates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("📄 Generar Lote y Exportar CSV", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            // =========================================================================
            // PESTAÑA 1: MODALIDAD B - EXPORTACIÓN PERSONALIZADA (BUSCADOR Y FILTROS)
            // =========================================================================
            1 -> {
                val costCenterOptions = listOf("TODOS", "S1 - Servicios Terreno", "S2 - Mantenimiento Operativo", "CC-001 - General")

                // Búsqueda dinámica y filtrado multicriterio
                val filteredCustomReports = allReports.filter { r ->
                    val isApproved = r.state == "APROBADO_FINANZAS"
                    val isExported = r.id in exportedReportIds

                    val matchesExportStatus = when (customFilterExportStatus) {
                        "PENDIENTES" -> isApproved && !isExported
                        "YA_EXPORTADAS" -> isExported
                        else -> isApproved // "TODAS"
                    }

                    val matchesCenter = customFilterCenter == "TODOS" || r.center.contains(customFilterCenter, ignoreCase = true)

                    val query = customSearchQuery.trim()
                    val matchesQuery = query.isBlank() ||
                            r.id.contains(query, ignoreCase = true) ||
                            r.description.contains(query, ignoreCase = true) ||
                            r.owner.contains(query, ignoreCase = true) ||
                            r.center.contains(query, ignoreCase = true)

                    matchesExportStatus && matchesCenter && matchesQuery
                }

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
                            text = "Modalidad B: Exportación Personalizada",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        // Buscador Dinámico
                        OutlinedTextField(
                            value = customSearchQuery,
                            onValueChange = { customSearchQuery = it },
                            label = { Text("🔍 Buscador dinámico") },
                            placeholder = { Text("Buscar por ID, nombre, técnico o centro...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                ChoiceDropdown(
                                    label = "Centro de Costo",
                                    selected = customFilterCenter,
                                    options = costCenterOptions,
                                    onValue = { customFilterCenter = it }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                ChoiceDropdown(
                                    label = "Estado Exportación",
                                    selected = when (customFilterExportStatus) {
                                        "YA_EXPORTADAS" -> "Ya exportadas"
                                        "TODAS" -> "Todas las aprobadas"
                                        else -> "Pendientes"
                                    },
                                    options = listOf("Pendientes", "Ya exportadas", "Todas las aprobadas"),
                                    onValue = { label ->
                                        customFilterExportStatus = when (label) {
                                            "Ya exportadas" -> "YA_EXPORTADAS"
                                            "Todas las aprobadas" -> "TODAS"
                                            else -> "PENDIENTES"
                                        }
                                    }
                                )
                            }
                        }

                        // Acciones de selección masiva
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val validSelectableIds = filteredCustomReports
                                        .filter { it.state == "APROBADO_FINANZAS" && it.id !in exportedReportIds }
                                        .map { it.id }
                                    customSelectedReportIds = customSelectedReportIds + validSelectableIds
                                },
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text("✓ Seleccionar visibles", fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    val visibleIds = filteredCustomReports.map { it.id }.toSet()
                                    customSelectedReportIds = customSelectedReportIds - visibleIds
                                },
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text("✗ Desmarcar visibles", fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = { customSelectedReportIds = emptySet() },
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("🧹 Limpiar", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Lista de resultados filtrados
                Text("Resultados encontrados (${filteredCustomReports.size}):", fontWeight = FontWeight.Bold)

                if (filteredCustomReports.isEmpty()) {
                    Text("No se encontraron rendiciones que coincidan con los criterios de búsqueda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredCustomReports.forEach { report ->
                            val isExported = report.id in exportedReportIds
                            val isChecked = customSelectedReportIds.contains(report.id)
                            val expList = getExpensesForReport(report.id)
                            val sumClp = expList.sumOf { it.converted }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isExported) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            customSelectedReportIds = if (checked) {
                                                customSelectedReportIds + report.id
                                            } else {
                                                customSelectedReportIds - report.id
                                            }
                                        },
                                        enabled = !isExported // Se impide volver a exportar rendiciones previamente registradas
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(report.description, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            if (isExported) {
                                                StatusChip(state = "EXPORTADO")
                                            } else {
                                                StatusChip(state = report.state)
                                            }
                                        }
                                        Text(
                                            text = "Técnico: ${report.owner} · ${report.center} · ${CurrencyConverter.formatAmount(BigDecimal(sumClp), "CLP")}",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Selección y Exportación
                val selectedCustomReports = approvedReports.filter { it.id in customSelectedReportIds && it.id !in exportedReportIds }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Resumen de selección personalizada", fontWeight = FontWeight.Bold)
                        Text("Rendiciones seleccionadas a exportar: ${selectedCustomReports.size}")
                        Text("Total CLP: ${CurrencyConverter.formatAmount(BigDecimal(selectedCustomReports.flatMap { getExpensesForReport(it.id) }.sumOf { it.converted }), "CLP")}")
                    }
                }

                // Monedas para exportación
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Monedas para exportación al ERP", fontWeight = FontWeight.Bold)
                        availableCurrencyOptions.forEach { (code, label) ->
                            val isChecked = selectedCurrencies.contains(code)
                            val isClp = code == "CLP"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = isChecked, onCheckedChange = { onToggleCurrency(code) }, enabled = !isClp)
                                Spacer(Modifier.width(8.dp))
                                Text(label, fontWeight = if (isClp) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (selectedCustomReports.isEmpty()) {
                            setNotice("Seleccione al menos una rendición pendiente para exportar")
                            return@Button
                        }
                        pendingExportReports = selectedCustomReports
                        pendingExportMode = "PERSONALIZADA"
                        exportClpOnlyFallback = false
                        launcher.launch("teqgastos_custom_erp_${System.currentTimeMillis()}.csv")
                    },
                    enabled = selectedCustomReports.isNotEmpty() && !isFetchingRates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("📄 Exportar Selección Personalizada a CSV", fontWeight = FontWeight.Bold)
                }
            }

            // =========================================================================
            // PESTAÑA 2: HISTORIAL DE EXPORTACIONES Y CONFIRMACIÓN ERP
            // =========================================================================
            2 -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Historial de Lotes de Exportación al ERP", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    if (exportHistoryRecords.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No hay lotes registrados en el historial de exportaciones.", fontSize = 14.sp)
                            }
                        }
                    } else {
                        exportHistoryRecords.forEach { record ->
                            var isExpanded by remember { mutableStateOf(false) }

                            Card(
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(record.exportCode, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            Text("Modo: ${record.mode} · ${record.fileName}", fontSize = 12.sp)
                                        }
                                        StatusChip(state = record.status)
                                    }

                                    HorizontalDivider()

                                    Text("• Generado por: ${record.actor} el ${dateTimeFormat.format(Date(record.createdAt))}", fontSize = 12.sp)
                                    Text("• Rendiciones: ${record.reportCount} · Gastos: ${record.expenseCount}", fontSize = 12.sp)
                                    Text("• Total CLP: ${CurrencyConverter.formatAmount(BigDecimal(record.totalClp), "CLP")} (${record.currencies})", fontWeight = FontWeight.Bold, fontSize = 13.sp)

                                    if (record.status == "IMPORTACION_CONFIRMADA") {
                                        Text(
                                            text = "✓ Importación confirmada por ${record.confirmedBy} el ${dateTimeFormat.format(Date(record.confirmedAt))}",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Button(
                                            onClick = { exportToConfirm = record },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Confirmar Importación al ERP", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }

                                    TextButton(onClick = { isExpanded = !isExpanded }) {
                                        Text(if (isExpanded) "▲ Ocultar rendiciones asociadas" else "▼ Ver rendiciones asociadas (${record.reportIds.size})", fontSize = 12.sp)
                                    }

                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            record.reportIds.forEach { rId ->
                                                val rep = allReports.firstOrNull { it.id == rId }
                                                Text("  • ${rep?.description ?: rId} (${rep?.owner ?: "N/A"})", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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

        append("# NOTAS DEL ARCHIVO PROVISIONAL DE EXPORTACION AL ERP:\n")
        append("# 1. Este archivo contiene 1 sola fila por gasto contable para evitar duplicación de movimientos.\n")
        append("# 2. Los montos originales se mantienen intactos en CLP como valor de referencia base.\n")
        ratesMap.values.distinctBy { "${it.code}_${it.date}" }.forEach { rate ->
            append("# Indicador ${rate.code}: 1 ${rate.code} = ${rate.value} CLP (Fecha tasa: ${rate.date}, Fuente: ${rate.source})\n")
        }
    }
}
