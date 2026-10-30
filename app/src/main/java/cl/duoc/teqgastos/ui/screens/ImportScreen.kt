package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.categories
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary

/**
 * Pantalla 10: Importar datos de traslados (TeqRuta CSV).
 */
@Composable
fun ImportScreen(
    report: Report,
    onBack: () -> Unit,
    onImportExpense: (cat: String, amount: Long, provider: String, date: String, key: String) -> Unit,
    onDone: () -> Unit,
    setNotice: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFileName by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                selectedFileName = uri.lastPathSegment ?: "archivo.csv"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()
                    ?.use { it.readText() } ?: error("El archivo está vacío")

                var count = 0
                content.lineSequence().drop(1).filter { it.isNotBlank() }.forEach { line ->
                    val p = line.split(',')
                    require(p.size >= 5) { "CSV inválido, faltan columnas en línea: $line" }
                    val key = "TEQRUTA:${p[0].trim()}"
                    val cat = p[1].trim()
                    require(cat in categories) { "Categoría desconocida en CSV: $cat" }
                    val amountVal = p[2].trim().toLongOrNull() ?: throw IllegalArgumentException("Monto inválido en CSV: ${p[2]}")
                    val providerVal = p[3].trim()
                    val dateVal = p[4].trim()

                    onImportExpense(cat, amountVal, providerVal, dateVal, key)
                    count++
                }
                setNotice("✓ Se importaron $count gastos correctamente a la rendición ${report.description}")
                onDone()
            } catch (e: Exception) {
                setNotice(e.message ?: "Error al importar CSV")
            }
        }
    }

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Importar Traslados TeqRuta",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Text(
                text = "Seleccione un archivo CSV para cargar masivamente traslados y peajes a la rendición actual:",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Formato esperado del archivo:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("id_linea, categoria, monto, proveedor, fecha", fontSize = 12.sp, color = TextSecondary)
                    Text("Ejemplo: 101, Combustible, 25000, Copec, 2025-02-28", fontSize = 12.sp, color = TextSecondary)
                }
            }

            if (selectedFileName != null) {
                Text(
                    text = "📄 Archivo seleccionado: $selectedFileName",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    launcher.launch(
                        arrayOf("text/*", "text/comma-separated-values", "application/octet-stream", "*/*")
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("📁 Seleccionar e Importar CSV", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            TextButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver al detalle")
            }
        }
    }
}
