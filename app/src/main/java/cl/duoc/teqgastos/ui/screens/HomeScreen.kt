package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.User
import cl.duoc.teqgastos.ui.components.ReportListItem
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary

/**
 * Pantalla 1 & 11: Inicio del Técnico y Lista de Mis Rendiciones con filtros por estado.
 */
@Composable
fun HomeScreen(
    reports: List<Report>,
    user: User,
    getExpensesForReport: (String) -> List<Expense>,
    onCreateNewReport: () -> Unit,
    onSelectReport: (Report) -> Unit
) {
    var selectedTabFilter by remember { mutableIntStateOf(0) } // 0: Todas, 1: Borrador, 2: Pendientes, 3: Aprobadas

    val filterOptions = listOf("Todas", "Borradores", "Pendientes", "Aprobadas")

    val filteredReports = reports.filter { r ->
        when (selectedTabFilter) {
            1 -> r.state == "BORRADOR"
            2 -> r.state in listOf("ENVIO_PENDIENTE", "PENDIENTE_JEFATURA", "OBSERVADO")
            3 -> r.state in listOf("APROBADO_JEFATURA", "APROBADO_FINANZAS")
            else -> true
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Encabezado de acciones principales para Técnico
        if (user.rol == "TECNICO") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onCreateNewReport,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("➕ Nueva rendición", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Pestañas de Filtro (Pantalla 11)
        ScrollableTabRow(
            selectedTabIndex = selectedTabFilter,
            edgePadding = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            filterOptions.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabFilter == index,
                    onClick = { selectedTabFilter = index },
                    text = { Text(title, fontWeight = if (selectedTabFilter == index) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Rendiciones (${filteredReports.size})",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        if (filteredReports.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                Text(
                    text = "No hay rendiciones registradas en esta categoría.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filteredReports,
                    key = { it.id }
                ) { report ->
                    val expenses = getExpensesForReport(report.id)
                    val totalSum = expenses.sumOf { it.converted }

                    ReportListItem(
                        report = report,
                        totalAmount = totalSum,
                        onClick = { onSelectReport(report) }
                    )
                }
            }
        }
    }
}
