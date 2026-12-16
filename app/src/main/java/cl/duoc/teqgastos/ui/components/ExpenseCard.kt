package cl.duoc.teqgastos.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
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
    onReceiptUpdated: (Expense, String) -> Unit,
    onDownloadReceipt: ((Expense, (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    var pendingAttachPath by remember { mutableStateOf("") }
    var stagingAttachPath by remember { mutableStateOf("") }
    var showImageViewer by remember { mutableStateOf(false) }
    var showDeleteReceiptConfirm by remember { mutableStateOf(false) }
    var showAttachSourceDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var isDownloadingReceipt by remember { mutableStateOf(false) }

    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingAttachPath.isNotBlank()) {
            stagingAttachPath = pendingAttachPath
            showPreviewDialog = true
        } else {
            pendingAttachPath = ""
        }
    }

    val attachGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                val file = File(directory, "gallery_att_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                stagingAttachPath = file.absolutePath
                showPreviewDialog = true
            } catch (_: Exception) {
            }
        }
    }

    val launchCardCamera = {
        try {
            val directory = File(context.filesDir, "receipts").apply { mkdirs() }
            val file = File(directory, "cam_${System.currentTimeMillis()}.jpg")
            pendingAttachPath = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            attachLauncher.launch(uri)
        } catch (_: Exception) {
        }
    }

    val launchCardGallery = {
        attachGalleryLauncher.launch("image/*")
    }

    if (showPreviewDialog && stagingAttachPath.isNotBlank()) {
        ReceiptPreviewDialog(
            imagePath = stagingAttachPath,
            onConfirm = {
                onReceiptUpdated(expense, stagingAttachPath)
                showPreviewDialog = false
                stagingAttachPath = ""
            },
            onRetakeCamera = {
                showPreviewDialog = false
                stagingAttachPath = ""
                launchCardCamera()
            },
            onSelectGallery = {
                showPreviewDialog = false
                stagingAttachPath = ""
                launchCardGallery()
            },
            onCancel = {
                showPreviewDialog = false
                stagingAttachPath = ""
            }
        )
    }

    if (showAttachSourceDialog) {
        AlertDialog(
            onDismissRequest = { showAttachSourceDialog = false },
            title = { Text("Seleccionar Comprobante", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Elija el origen de la fotografía para el comprobante:")
                    Button(
                        onClick = {
                            showAttachSourceDialog = false
                            launchCardCamera()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📷 Tomar fotografía con cámara")
                    }
                    OutlinedButton(
                        onClick = {
                            showAttachSourceDialog = false
                            launchCardGallery()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🖼️ Seleccionar desde galería")
                    }
                    OutlinedButton(
                        onClick = {
                            showAttachSourceDialog = false
                            try {
                                val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                                val testFile = File(directory, "test_receipt_demo.jpg")
                                if (!testFile.exists()) {
                                    testFile.writeText("TEQGASTOS_TEST_RECEIPT_DEMO_CONTENT")
                                }
                                stagingAttachPath = testFile.absolutePath
                                showPreviewDialog = true
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🧪 Usar fotografía de prueba")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { showAttachSourceDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showImageViewer) {
        AlertDialog(
            onDismissRequest = { showImageViewer = false },
            title = { Text("Visualizar Comprobante", fontWeight = FontWeight.Bold) },
            text = {
                if (expense.receiptPath.isBlank() || !File(expense.receiptPath).exists()) {
                    Text("Este gasto no tiene un comprobante adjunto.")
                } else {
                    val bitmap = remember(expense.receiptPath) {
                        try {
                            BitmapFactory.decodeFile(expense.receiptPath)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Comprobante en tamaño grande",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                        )
                    } else {
                        Text("Este gasto no tiene un comprobante adjunto.")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showImageViewer = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showDeleteReceiptConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteReceiptConfirm = false },
            title = { Text("Eliminar Comprobante") },
            text = { Text("¿Estás seguro de que deseas eliminar este comprobante? El gasto quedará sin respaldo y no podrás enviar la rendición hasta adjuntar uno nuevo.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteReceiptConfirm = false
                        onReceiptUpdated(expense, "")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteReceiptConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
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

            val hasLocalFile = expense.receiptPath.isNotBlank() && File(expense.receiptPath).exists()

            if (hasLocalFile || onDownloadReceipt != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (hasLocalFile) "Comprobante adjuntado" else "Comprobante en servidor",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(
                        onClick = {
                            if (hasLocalFile) {
                                showImageViewer = true
                            } else if (onDownloadReceipt != null) {
                                isDownloadingReceipt = true
                                onDownloadReceipt(expense) { downloadedPath ->
                                    isDownloadingReceipt = false
                                    if (downloadedPath.isNotBlank()) {
                                        showImageViewer = true
                                    }
                                }
                            }
                        },
                        enabled = !isDownloadingReceipt
                    ) {
                        if (isDownloadingReceipt) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(4.dp))
                            Text("Descargando...", style = MaterialTheme.typography.labelSmall)
                        } else {
                            Text("Ver comprobante")
                        }
                    }
                }
            } else {
                Text(
                    "Comprobante: Sin respaldo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (canEdit && expense.receiptPath.isNotBlank()) {
                TextButton(
                    onClick = { showDeleteReceiptConfirm = true },
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("🗑️ Eliminar comprobante", style = MaterialTheme.typography.labelSmall)
                }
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
                        onClick = { showAttachSourceDialog = true },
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
