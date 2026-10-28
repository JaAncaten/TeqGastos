package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.categories

@Composable
fun ImportScreen(
    report: Report,
    onBack: () -> Unit,
    onImportExpense: (cat: String, amount: Long, provider: String, date: String, key: String) -> Unit,
    onDone: () -> Unit,
    setNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()
                        ?.use { it.readText() } ?: error("Archivo vacío")
                    var count = 0
                    content.lineSequence().drop(1).filter { it.isNotBlank() }.forEach { line ->
                        val p = line.split(',')
                        require(p.size >= 5) { "CSV: faltan columnas en línea: $line" }
                        val key = "TEQRUTA:${p[0].trim()}"
                        val cat = p[1].trim()
                        require(cat in categories) { "Categoría desconocida en CSV: $cat" }
                        val amountVal = p[2].trim().toLongOrNull() ?: throw IllegalArgumentException("Monto inválido en CSV: ${p[2]}")
                        val providerVal = p[3].trim()
                        val dateVal = p[4].trim()

                        onImportExpense(cat, amountVal, providerVal, dateVal, key)
                        count++
                    }
                    setNotice("Importados $count gastos. Faltan los comprobantes requeridos.")
                    onDone()
                } catch (e: Exception) {
                    setNotice(e.message ?: "Error de importación")
                }
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Importar traslados · demostración", style = MaterialTheme.typography.titleLarge)
        Text("Formato CSV local de prueba: id_linea,categoria,monto,proveedor,fecha. No es una conexión real con TeqRuta.")
        Button(
            onClick = {
                launcher.launch(
                    arrayOf("text/*", "text/comma-separated-values", "application/octet-stream")
                )
            }
        ) { Text("Seleccionar CSV") }
        TextButton(onClick = onBack) { Text("Volver") }
    }
}
