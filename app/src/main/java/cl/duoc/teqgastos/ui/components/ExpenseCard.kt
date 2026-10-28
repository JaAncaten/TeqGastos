package cl.duoc.teqgastos.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.utils.money
import java.io.File

@Composable
fun ExpenseCard(
    expense: Expense,
    report: Report,
    canEdit: Boolean,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    onReceiptUpdated: (Expense, String) -> Unit
) {
    val context = LocalContext.current
    var pendingAttachPath by remember { mutableStateOf("") }

    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingAttachPath.isNotBlank()) {
            onReceiptUpdated(expense, pendingAttachPath)
        }
        pendingAttachPath = ""
    }

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "${expense.category} — ${money(expense.converted)}",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Text("Proveedor: ${expense.provider}")
            Text("Fecha: ${expense.expenseDate}")
            Text("Medio de pago: ${expense.paymentMethod}")
            Text(
                "${expense.currency} ${money(expense.amount)} · Sincronización: ${expense.syncState}",
                style = MaterialTheme.typography.labelSmall
            )
            if (expense.notes.isNotBlank()) {
                Text("Observaciones: ${expense.notes}", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(4.dp))

            if (expense.receiptPath.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Comprobante adjuntado",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        try {
                            val f = File(expense.receiptPath)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "image/jpeg")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }) {
                        Text("Ver comprobante")
                    }
                }
            } else {
                Text(
                    "Comprobante: Sin respaldo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (canEdit) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Acciones:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onEdit(expense) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("Editar gasto", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                                val file = File(directory, "${System.currentTimeMillis()}.jpg")
                                pendingAttachPath = file.absolutePath
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                                attachLauncher.launch(uri)
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (expense.receiptPath.isBlank()) "Adjuntar comprobante" else "Reemplazar comprobante",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    OutlinedButton(
                        onClick = { onDelete(expense) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("Eliminar gasto", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
