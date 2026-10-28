package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.DemoUser
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.components.ExpenseCard
import cl.duoc.teqgastos.utils.money

@Composable
fun DetailScreen(
    report: Report,
    expenses: List<Expense>,
    user: DemoUser,
    paid: Boolean,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onReceiptUpdated: (Expense, String) -> Unit,
    onSubmitReport: () -> Unit,
    onDemoDeliver: () -> Unit,
    onApproveOrReject: (String, String) -> Unit,
    onFinalApprove: () -> Unit,
    onRecordPayment: (Long, String) -> Unit,
    onImportTeqRuta: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var paymentAmount by remember { mutableStateOf("") }
    var paymentReference by remember { mutableStateOf("") }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }

    if (expenseToDelete != null) {
        AlertDialog(
            onDismissRequest = { expenseToDelete = null },
            title = { Text("Eliminar gasto") },
            text = { Text("¿Estás seguro de que deseas eliminar este gasto?") },
            confirmButton = {
                Button(
                    onClick = {
                        val target = expenseToDelete!!
                        expenseToDelete = null
                        onDeleteExpense(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { expenseToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(report.description, style = MaterialTheme.typography.titleLarge)
        Text("Estado: ${report.state} · ${report.center}")
        Text("Total rendido: ${money(expenses.sumOf { it.converted })}", fontWeight = FontWeight.Bold)

        if (user.rol == "TECNICO" && report.state == "BORRADOR") {
            Button(onClick = onAddExpense) { Text("+ Agregar gasto") }
            OutlinedButton(onClick = onImportTeqRuta) { Text("Importar TeqRuta (CSV de prueba)") }
            Button(onClick = onSubmitReport) { Text("Enviar rendición (queda pendiente)") }
        }

        if (user.rol == "TECNICO" && report.state == "ENVIO_PENDIENTE") {
            Text("Pendiente de entrega al servidor. No hay backend configurado.")
            OutlinedButton(onClick = onDemoDeliver) { Text("Simular recepción en servidor (solo demo)") }
        }

        if (user.rol == "JEFATURA" && report.state == "PENDIENTE_JEFATURA") {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Motivo al observar/rechazar") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { onApproveOrReject("APROBADO_JEFATURA", "") }) { Text("Aprobar") }
            OutlinedButton(
                onClick = { onApproveOrReject("OBSERVADO", reason) },
                enabled = reason.isNotBlank()
            ) { Text("Observar") }
            OutlinedButton(
                onClick = { onApproveOrReject("RECHAZADO", reason) },
                enabled = reason.isNotBlank()
            ) { Text("Rechazar") }
        }

        if (user.rol == "FINANZAS" && report.state == "APROBADO_JEFATURA") {
            Button(onClick = onFinalApprove) { Text("Aprobar finalmente") }
        }

        if (user.rol == "FINANZAS" && report.state == "APROBADO_FINANZAS") {
            Text(if (paid) "Pago externo registrado" else "Registrar pago ya realizado fuera de la aplicación")
            if (!paid) {
                OutlinedTextField(
                    value = paymentAmount,
                    onValueChange = { paymentAmount = it },
                    label = { Text("Monto CLP") }
                )
                OutlinedTextField(
                    value = paymentReference,
                    onValueChange = { paymentReference = it },
                    label = { Text("Referencia de pago") }
                )
                Button(onClick = {
                    onRecordPayment(paymentAmount.toLongOrNull() ?: 0L, paymentReference)
                }) { Text("Registrar pago") }
            }
        }

        HorizontalDivider()
        Text("Gastos (${expenses.size})", style = MaterialTheme.typography.titleMedium)

        expenses.forEach { e ->
            ExpenseCard(
                expense = e,
                report = report,
                canEdit = user.rol == "TECNICO" && report.state == "BORRADOR",
                onEdit = onEditExpense,
                onDelete = { expenseToDelete = it },
                onReceiptUpdated = onReceiptUpdated
            )
        }

        TextButton(onClick = onBack) { Text("Volver al listado") }
        Spacer(Modifier.height(12.dp))
    }
}
