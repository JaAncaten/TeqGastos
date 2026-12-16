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
import cl.duoc.teqgastos.ui.components.ReportListItem
import cl.duoc.teqgastos.ui.theme.StatusGreenDark
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary

/**
 * Pantalla 7: Registrar Pago - Gestión de Pagos Externos para Finanzas.
 */
@Composable
fun PaymentsScreen(
    approvedReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    isPaid: (String) -> Boolean,
    onSelectReport: (Report) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Registro de Pagos Externos (Finanzas)",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Text(
            text = "Rendiciones aprobadas finalmente listas para registrar comprobante o número de transferencia:",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        if (approvedReports.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                Text(
                    text = "No hay rendiciones aprobadas finalmente para gestión de pago.",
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
                    items = approvedReports,
                    key = { it.id }
                ) { report ->
                    val expenses = getExpensesForReport(report.id)
                    val totalSum = expenses.sumOf { it.converted }
                    val paidState = isPaid(report.id)

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportListItem(
                                report = report,
                                totalAmount = totalSum,
                                onClick = { onSelectReport(report) }
                            )

                            if (paidState) {
                                Text(
                                    text = "✓ Pago externo registrado",
                                    color = StatusGreenDark,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                OutlinedButton(
                                    onClick = { onSelectReport(report) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Registrar transferencia/referencia")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
