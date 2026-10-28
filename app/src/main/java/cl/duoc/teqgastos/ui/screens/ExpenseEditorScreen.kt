package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.categories
import cl.duoc.teqgastos.model.paymentMethods
import cl.duoc.teqgastos.ui.components.ChoiceDropdown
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
    var amount by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.amount?.toString() ?: "") }
    var provider by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.provider ?: "") }
    var date by remember(expenseToEdit) {
        mutableStateOf(
            expenseToEdit?.expenseDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        )
    }
    var method by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.paymentMethod ?: paymentMethods[0]) }
    var currency by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.currency ?: "CLP") }
    var rate by remember(expenseToEdit) {
        mutableStateOf(
            if (expenseToEdit != null && expenseToEdit.currency != "CLP" && expenseToEdit.rate > 0) {
                expenseToEdit.rate.toString()
            } else ""
        )
    }
    var notes by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.notes ?: "") }
    var receipt by remember(expenseToEdit) { mutableStateOf(expenseToEdit?.receiptPath ?: "") }
    var pendingPath by remember { mutableStateOf("") }

    val takePictureLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) receipt = pendingPath else pendingPath = ""
        }

    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (isEditing) "Editar gasto" else "Agregar gasto", style = MaterialTheme.typography.titleLarge)

        ChoiceDropdown("Categoría", category, categories) { category = it }

        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
            label = { Text("Monto (número entero)") },
            modifier = Modifier.fillMaxWidth()
        )

        ChoiceDropdown("Moneda", currency, listOf("CLP", "USD", "UF")) { currency = it }

        if (currency != "CLP") {
            OutlinedTextField(
                value = rate,
                onValueChange = { rate = it },
                label = { Text("Tasa CLP por unidad · manual de demostración") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "No consulta aún la fuente pública requerida por el caso.",
                style = MaterialTheme.typography.labelSmall
            )
        }

        OutlinedTextField(
            value = provider,
            onValueChange = { provider = it },
            label = { Text("Proveedor") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Fecha AAAA-MM-DD") },
            modifier = Modifier.fillMaxWidth()
        )

        ChoiceDropdown("Medio de pago", method, paymentMethods) { method = it }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Descripción (opcional)") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(onClick = {
            try {
                val directory = File(context.filesDir, "receipts").apply { mkdirs() }
                val file = File(directory, "${System.currentTimeMillis()}.jpg")
                pendingPath = file.absolutePath
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                takePictureLauncher.launch(uri)
            } catch (e: Exception) {
                setNotice("Error al abrir cámara: ${e.message ?: "no disponible"}")
            }
        }) {
            Text(if (receipt.isBlank()) "Fotografiar comprobante" else "Volver a fotografiar")
        }

        if (receipt.isNotBlank()) {
            Text("Comprobante guardado de manera privada", style = MaterialTheme.typography.labelSmall)
        }

        Button(
            onClick = {
                try {
                    val v = amount.toLongOrNull() ?: 0L
                    require(v > 0) { "El monto debe ser un entero mayor a 0" }
                    require(provider.isNotBlank()) { "Ingrese el nombre del proveedor" }
                    require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Fecha inválida (formato AAAA-MM-DD)" }
                    val parsedRate = if (currency == "CLP") 1.0 else rate.toDoubleOrNull() ?: 0.0
                    require(currency == "CLP" || parsedRate > 0) { "Ingrese una tasa de cambio válida mayor a 0" }

                    onSaveExpense(
                        category,
                        v,
                        currency,
                        provider,
                        date,
                        method,
                        receipt,
                        notes,
                        parsedRate
                    )
                } catch (e: Exception) {
                    setNotice(e.message ?: "No se pudo guardar")
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isEditing) "Guardar cambios" else "Guardar gasto offline")
        }

        TextButton(onClick = onBack) { Text("Volver") }
        Spacer(Modifier.height(12.dp))
    }
}
