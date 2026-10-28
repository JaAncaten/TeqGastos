package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CreateReportScreen(
    onBack: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var center by remember { mutableStateOf("CC-001") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nueva rendición", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Descripción") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = center,
            onValueChange = { center = it },
            label = { Text("Centro de costo (demo)") },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Los centros de costo son datos de ejemplo; la lista real debe proporcionarla TEQMED.",
            style = MaterialTheme.typography.bodySmall
        )
        Button(
            onClick = { onCreate(title, center) },
            enabled = title.isNotBlank() && center.isNotBlank()
        ) {
            Text("Crear borrador")
        }
        TextButton(onClick = onBack) {
            Text("Volver")
        }
    }
}
