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
import cl.duoc.teqgastos.ui.components.ChoiceDropdown
import cl.duoc.teqgastos.ui.components.ExpenseCard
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
import cl.duoc.teqgastos.data.remote.dto.ReportDecisionResponse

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
    onDownloadReceipt: ((Expense, (String) -> Unit) -> Unit)? = null,
    onSubmitReport: () -> Unit,
    onUpdateReport: (String, String) -> Unit,
    onDeleteReport: () -> Unit,
    onDemoDeliver: () -> Unit,
    onApproveOrReject: (String, String) -> Unit,
    onFinalApprove: () -> Unit,
    onRecordPayment: (Long, String) -> Unit,
    onImportTeqRuta: () -> Unit,
    decisionHistory: List<ReportDecisionResponse> = emptyList()
) {
    var reason by remember { mutableStateOf("") }
    var paymentAmount by remember { mutableStateOf("") }
    var paymentReference by remember { mutableStateOf("") }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteReportConfirm by remember { mutableStateOf(false) }
    var editTitle by remember(report) { mutableStateOf(report.description) }
    val costCenterOptions = listOf("S1 - Servicios Terreno", "S2 - Mantenimiento Operativo", "CC-001 - General")
    var editCenter by remember(report) { mutableStateOf(report.center.ifBlank { costCenterOptions[0] }) }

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

    if (showDeleteReportConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteReportConfirm = false },
            title = { Text("Eliminar Rendición", fontWeight = FontWeight.Bold) },
            text = { Text("¿Estás seguro de eliminar esta rendición? Se eliminarán también todos sus gastos y comprobantes asociados. Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteReportConfirm = false
                        onDeleteReport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar rendición")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteReportConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Editar Rendición", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Descripción de la rendición") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ChoiceDropdown(
                        label = "Área / Centro de costo",
                        selected = editCenter,
                        options = costCenterOptions,
                        onValue = { editCenter = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editTitle.isNotBlank()) {
                            onUpdateReport(editTitle, editCenter)
                            showEditDialog = false
                        }
                    },
                    enabled = editTitle.isNotBlank()
                ) {
                    Text("Guardar cambios")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEditDialog = false }) {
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.description,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "ID: ${report.id} · Propietario: ${report.owner}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusChip(state = report.state)
        }

        Card(
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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

        // Acciones específicas para Técnico (BORRADOR y propietario)
        if (user.rol == "TECNICO" && report.state == "BORRADOR" && report.owner == user.id) {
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
                        onClick = { showEditDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("✏️ Editar rendición", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onImportTeqRuta,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📥 Importar TeqRuta (CSV de traslados)")
                    }

                    val allHaveReceipts = expenses.isNotEmpty() && expenses.all { it.receiptPath.isNotBlank() && java.io.File(it.receiptPath).exists() }
                    Button(
                        onClick = {
                            if (allHaveReceipts) {
                                onSubmitReport()
                            }
                        },
                        enabled = allHaveReceipts,
                        colors = ButtonDefaults.buttonColors(containerColor = if (allHaveReceipts) StatusGreenDark else Color.Gray),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🚀 Enviar rendición a Jefatura", fontWeight = FontWeight.Bold)
                    }
                    if (!allHaveReceipts) {
                        Text(
                            "No puedes enviar esta rendición porque tiene gastos sin comprobante. Adjunta nuevamente los comprobantes faltantes.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedButton(
                        onClick = { showDeleteReportConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🗑️ Eliminar rendición", fontWeight = FontWeight.Bold)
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
                    Text("⏳ Rendición guardada localmente. Pendiente de sincronización.", fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onSubmitReport,
                        colors = ButtonDefaults.buttonColors(containerColor = PetroleumBluePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🔄 Reintentar envío a Jefatura", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onDemoDeliver, modifier = Modifier.fillMaxWidth()) {
                        Text("Simular recepción local (Demo)")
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

        // Acciones específicas para Finanzas (Pantalla 7)
        if (user.rol == "FINANZAS" && report.state == "APROBADO_JEFATURA") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Revisión de Finanzas", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Button(
                        onClick = onFinalApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreenDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("✓ Otorgar Aprobación Final", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (user.rol == "FINANZAS" && report.state == "APROBADO_FINANZAS") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Gestión de Pago Externo", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (paid) {
                        Text("✓ Pago registrado exitosamente en el sistema", fontWeight = FontWeight.Bold, color = StatusGreenDark)
                    } else {
                        val amtParsed = paymentAmount.toLongOrNull() ?: 0L
                        OutlinedTextField(
                            value = paymentAmount,
                            onValueChange = { paymentAmount = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Monto pagado ($ CLP)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paymentReference,
                            onValueChange = { paymentReference = it },
                            label = { Text("Referencia / N° Transferencia") },
                            placeholder = { Text("ej. TR-998231") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (amtParsed > 0 && paymentReference.isNotBlank()) {
                                    onRecordPayment(amtParsed, paymentReference)
                                }
                            },
                            enabled = amtParsed > 0 && paymentReference.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Registrar Pago Externo", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }



// Historial de decisiones registrado en el backend
        if (user.rol == "JEFATURA") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Historial de decisiones",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )

                    if (decisionHistory.isEmpty()) {
                        Text(
                            text = "No hay decisiones registradas para esta rendición.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        decisionHistory.forEach { decision ->
                            HorizontalDivider()

                            val decisionColor = when (decision.action) {
                                "APROBAR" -> StatusGreenDark
                                "OBSERVAR" -> Color(0xFFED6C02)
                                "RECHAZAR" -> StatusRedDark
                                else -> TextSecondary
                            }

                            Text(
                                text = when (decision.action) {
                                    "APROBAR" -> "✓ APROBACIÓN"
                                    "OBSERVAR" -> "⚠ OBSERVACIÓN"
                                    "RECHAZAR" -> "✕ RECHAZO"
                                    else -> decision.action
                                },
                                fontWeight = FontWeight.Bold,
                                color = decisionColor
                            )

                            Text(
                                text = "Responsable: ${decision.actor}",
                                fontSize = 13.sp,
                                color = TextPrimary
                            )

                            Text(
                                text = "Estado anterior: ${decision.previousState}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )

                            Text(
                                text = "Estado nuevo: ${decision.newState}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )

                            Text(
                                text = "Motivo: ${decision.reason ?: "Sin observaciones"}",
                                fontSize = 13.sp,
                                color = TextPrimary
                            )

                            Text(
                                text = "Fecha: ${decision.createdAt}",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }


        // Listado de Gastos de la Rendición
        Text(

            text = "Gastos incluidos (${expenses.size}):",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (expenses.isEmpty()) {
            Text(
                text = "No hay gastos registrados en esta rendición.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                expenses.forEach { expense ->
                    ExpenseCard(
                        expense = expense,
                        report = report,
                        canEdit = (user.rol == "TECNICO" && report.state == "BORRADOR"),
                        onEdit = { onEditExpense(it) },
                        onDelete = { expenseToDelete = it },
                        onReceiptUpdated = { exp, path -> onReceiptUpdated(exp, path) },
                        onDownloadReceipt = onDownloadReceipt
                    )
                }
            }
        }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver")
        }
        Spacer(Modifier.height(16.dp))
    }
}
