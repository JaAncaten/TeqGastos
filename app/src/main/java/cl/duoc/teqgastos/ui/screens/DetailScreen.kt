package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.User
import cl.duoc.teqgastos.ui.components.ExpenseListItem
import cl.duoc.teqgastos.ui.components.StatusChip
import cl.duoc.teqgastos.ui.theme.PetroleumBluePrimary
import cl.duoc.teqgastos.ui.theme.StatusGreenDark
import cl.duoc.teqgastos.ui.theme.StatusRedDark
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary
import cl.duoc.teqgastos.utils.money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla 3 & 6: Detalle de Rendición y Revisión de Jefatura.
 */
@Composable
fun DetailScreen(
    report: Report,
    expenses: List<Expense>,
    user: User,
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

    val formattedDate = try {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(report.createdAt))
    } catch (_: Exception) {
        ""
    }

    val totalSum = expenses.sumOf { it.converted }

    if (expenseToDelete != null) {
        AlertDialog(
            onDismissRequest = { expenseToDelete = null },
            title = { Text("Eliminar gasto") },
            text = { Text("¿Estás seguro de que deseas eliminar este gasto de la rendición?") },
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
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Tarjeta de Resumen de la Rendición
        Card(
            shape = MaterialTheme.shapes.medium,
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.description,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(state = report.state)
                }

                Text(
                    text = "Área/Centro de costo: ${report.center} · Fecha: $formattedDate",
                    fontSize = 13.sp,
                    color = TextSecondary
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "TOTAL RENDIDO:",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${money(totalSum)} CLP",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PetroleumBluePrimary
                    )
                }
            }
        }

        // Acciones específicas para Técnico
        if (user.rol == "TECNICO" && report.state == "BORRADOR") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Acciones del Técnico", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Button(
                        onClick = onAddExpense,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("➕ Agregar gasto en CLP", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onImportTeqRuta,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📥 Importar TeqRuta (CSV de traslados)")
                    }
                    Button(
                        onClick = onSubmitReport,
                        enabled = expenses.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreenDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🚀 Enviar rendición a Jefatura", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (user.rol == "TECNICO" && report.state == "ENVIO_PENDIENTE") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("⏳ Rendición enviada. Pendiente de recepción.", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = onDemoDeliver, modifier = Modifier.fillMaxWidth()) {
                        Text("Simular recepción en servidor (Demo)")
                    }
                }
            }
        }

        // Acciones específicas para Jefatura (Pantalla 6)
        if (user.rol == "JEFATURA" && report.state == "PENDIENTE_JEFATURA") {
            Card(
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Revisión de Jefatura",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Motivo / Observaciones") },
                        placeholder = { Text("Requerido al observar o rechazar...") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onApproveOrReject("APROBADO_JEFATURA", "") },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreenDark),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Aprobar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = { onApproveOrReject("OBSERVADO", reason) },
                            enabled = reason.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFED6C02)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Observar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = { onApproveOrReject("RECHAZADO", reason) },
                            enabled = reason.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusRedDark),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Rechazar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Acciones específicas para Finanzas
        if (user.rol == "FINANZAS" && report.state == "APROBADO_JEFATURA") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Revisión de Finanzas", fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onFinalApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreenDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aprobar finalmente", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (user.rol == "FINANZAS" && report.state == "APROBADO_FINANZAS") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Gestión de Pago Externo", fontWeight = FontWeight.Bold)
                    if (paid) {
                        Text("✓ Pago externo registrado correctamente.", color = StatusGreenDark, fontWeight = FontWeight.Bold)
                    } else {
                        OutlinedTextField(
                            value = paymentAmount,
                            onValueChange = { paymentAmount = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Monto pagado ($ CLP)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paymentReference,
                            onValueChange = { paymentReference = it },
                            label = { Text("N.º de transferencia / referencia de pago") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onRecordPayment(paymentAmount.toLongOrNull() ?: 0L, paymentReference)
                            },
                            enabled = paymentAmount.isNotBlank() && paymentReference.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Registrar Pago", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Lista de Gastos Asociados
        Text(
            text = "Gastos Registrados (${expenses.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (expenses.isEmpty()) {
            Text("No hay gastos registrados en esta rendición.", color = TextSecondary, fontSize = 14.sp)
        } else {
            expenses.forEach { exp ->
                ExpenseListItem(
                    expense = exp,
                    canEdit = user.rol == "TECNICO" && report.state == "BORRADOR",
                    onEdit = onEditExpense,
                    onDelete = { expenseToDelete = it }
                )
            }
        }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver al listado")
        }

        Spacer(Modifier.height(16.dp))
    }
}
