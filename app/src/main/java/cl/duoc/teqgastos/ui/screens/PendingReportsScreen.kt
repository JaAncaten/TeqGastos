package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.components.ReportListItem
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary

/**
 * Pantalla 5: Rendiciones pendientes para revisión de Jefatura.
 */
@Composable
fun PendingReportsScreen(
    pendingReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    onSelectReport: (Report) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Rendiciones Pendientes de Aprobación",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Text(
            text = "Rendiciones de su equipo que requieren revisión y decisión:",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        if (pendingReports.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                Text(
                    text = "🎉 No hay rendiciones pendientes de aprobación en este momento.",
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
                    items = pendingReports,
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
