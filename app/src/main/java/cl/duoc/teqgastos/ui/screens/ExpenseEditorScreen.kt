package cl.duoc.teqgastos.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.categories
import cl.duoc.teqgastos.model.paymentMethods
import cl.duoc.teqgastos.ui.components.ChoiceDropdown
import cl.duoc.teqgastos.ui.components.ReceiptPreviewDialog
import cl.duoc.teqgastos.utils.Validations
import cl.duoc.teqgastos.utils.money
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExpenseEditorScreen(
    report: Report,
    expenseToEdit: Expense? = null,
    onBack: () -> Unit,
    onSaveExpense: (
        category: String,
        amount: Long,
        currency: String,
        provider: String,
        date: String,
        method: String,
        receipt: String,
        notes: String,
        rate: Double
    ) -> Unit,
    setNotice: (String) -> Unit
) {
    val isEditing = expenseToEdit != null
    val context = LocalContext.current

    var category by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.category ?: categories[0]) }
    var amountStr by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.amount?.toString() ?: "") }
    var provider by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.provider ?: "") }
    var date by remember(expenseToEdit) {
        mutableStateOf(
            expenseToEdit?.expenseDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        )
    }
    var method by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.paymentMethod ?: paymentMethods[0]) }
    // Moneda por defecto CLP según requerimiento técnico
    val currency = remember(expenseToEdit) { expenseToEdit?.currency ?: "CLP" }
    var rateStr by remember(expenseToEdit) {
        mutableStateOf(
            if (expenseToEdit != null && expenseToEdit.currency != "CLP" && expenseToEdit.rate > 0) {
                expenseToEdit.rate.toString()
            } else "1.0"
        )
    }
    var notes by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.notes ?: "") }
    var receipt by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.receiptPath ?: "") }
    var pendingPath by remember { mutableStateOf("") }
    var stagingReceiptPath by remember { mutableStateOf("") }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val takePictureLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok && pendingPath.isNotBlank()) {
                stagingReceiptPath = pendingPath
                showPreviewDialog = true
            } else {
                pendingPath = ""
            }
        }

    val pickImageLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                try {
                    val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                    val file = File(directory, "gallery_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        file.outputStream().use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    stagingReceiptPath = file.absolutePath
                    showPreviewDialog = true
                } catch (e: Exception) {
                    setNotice("Error al cargar imagen de la galería: ${e.message}")
                }
            }
        }

    val launchCamera = {
        try {
            val directory = File(context.filesDir, "receipts").apply { mkdirs() }
            val file = File(directory, "cam_${System.currentTimeMillis()}.jpg")
            pendingPath = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            setNotice("Error al abrir la cámara: ${e.message ?: "no disponible"}")
        }
    }

    val launchGallery = {
        pickImageLauncher.launch("image/*")
    }

    if (showPreviewDialog && stagingReceiptPath.isNotBlank()) {
        ReceiptPreviewDialog(
            imagePath = stagingReceiptPath,
            onConfirm = {
                receipt = stagingReceiptPath
                showPreviewDialog = false
                stagingReceiptPath = ""
            },
            onRetakeCamera = {
                showPreviewDialog = false
                stagingReceiptPath = ""
                launchCamera()
            },
            onSelectGallery = {
                showPreviewDialog = false
                stagingReceiptPath = ""
                launchGallery()
            },
            onCancel = {
                showPreviewDialog = false
                stagingReceiptPath = ""
            }
        )
    }

    val amountLong = amountStr.toLongOrNull() ?: 0L
    val currentCap = Validations.getCategoryCap(category)
    val isOverCap = amountLong > currentCap

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (isEditing) "Editar gasto" else "Agregar gasto en CLP",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Column {
            ChoiceDropdown("Categoría", category, categories) { category = it }
            Text(
                text = "Tope máximo permitido para $category: ${money(currentCap)} CLP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )
        }

        // Campo de Monto en Pesos Chilenos ($ CLP)
        Column {
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                label = { Text("Monto en Pesos Chilenos ($ CLP)") },
                prefix = { Text("$ ") },
                suffix = { Text("CLP") },
                singleLine = true,
                isError = isOverCap,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            if (isOverCap) {
                Text(
                    text = "⚠️ El monto (${money(amountLong)}) supera el tope máximo de ${money(currentCap)} CLP permitido para $category",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            } else if (amountLong > 0) {
                Text(
                    text = "Monto a registrar: ${money(amountLong)} CLP",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
        }

        // Si se trata de un gasto editado que venía originalmente en otra moneda, se conservan sus datos
        if (currency != "CLP") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Gasto emitido en moneda extranjera: $currency", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = rateStr,
                        onValueChange = { rateStr = it },
                        label = { Text("Tasa de referencia ($currency a CLP)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        OutlinedTextField(
            value = provider,
            onValueChange = { provider = it },
            label = { Text("Proveedor") },
            placeholder = { Text("ej. Copec, Shell, Restaurant, etc.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Fecha del gasto (AAAA-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        ChoiceDropdown("Medio de pago", method, paymentMethods) { method = it }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notas / Descripción (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )

        // Sección de Comprobante con las 3 alternativas
        Text("Comprobante de Gasto (Obligatorio para enviar rendición)", fontWeight = FontWeight.Bold, fontSize = 14.sp)

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = launchCamera,
                modifier = Modifier.weight(1f)
            ) {
                Text("📷 Cámara", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = launchGallery,
                modifier = Modifier.weight(1f)
            ) {
                Text("🖼️ Galería", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    try {
                        val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                        val testFile = File(directory, "test_receipt_demo.jpg")
                        if (!testFile.exists()) {
                            testFile.writeText("TEQGASTOS_TEST_RECEIPT_DEMO_CONTENT")
                        }
                        stagingReceiptPath = testFile.absolutePath
                        showPreviewDialog = true
                    } catch (e: Exception) {
                        setNotice("Error al asignar fotografía de prueba: ${e.message}")
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("🧪 Prueba", fontSize = 12.sp)
            }
        }

        if (receipt.isNotBlank()) {
            val bitmap = remember(receipt) {
                try {
                    BitmapFactory.decodeFile(receipt)
                } catch (_: Exception) {
                    null
                }
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Vista previa del comprobante",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            }
            Text(
                "✓ Comprobante asociado: ${File(receipt).name}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Button(
            onClick = {
                try {
                    require(amountLong > 0) { "El monto debe ser mayor a $0 CLP" }
                    require(!isOverCap) { "El monto (${money(amountLong)}) supera el tope máximo de ${money(currentCap)} CLP para $category" }
                    require(provider.isNotBlank()) { "Ingrese el nombre del proveedor" }
                    require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Fecha inválida (usar formato AAAA-MM-DD)" }
                    val parsedRate = if (currency == "CLP") 1.0 else rateStr.toDoubleOrNull() ?: 0.0
                    require(currency == "CLP" || parsedRate > 0) { "Ingrese una tasa de cambio válida mayor a 0" }

                    onSaveExpense(
                        category,
                        amountLong,
                        currency,
                        provider,
                        date,
                        method,
                        receipt,
                        notes,
                        parsedRate
                    )
                } catch (e: Exception) {
                    setNotice(e.message ?: "No se pudo guardar el gasto")
                }
            },
            enabled = !isOverCap,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isEditing) "Guardar cambios" else "Guardar gasto en CLP")
        }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
        Spacer(Modifier.height(12.dp))
    }
}
