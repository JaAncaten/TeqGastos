package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.ui.components.ChoiceDropdown

/**
 * Pantalla 2: Nueva Rendición.
 */
@Composable
fun CreateReportScreen(
    onBack: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    val costCenterOptions = listOf("S1 - Servicios Terreno", "S2 - Mantenimiento Operativo", "CC-001 - General")
    var selectedCenter by remember { mutableStateOf(costCenterOptions[0]) }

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
                text = "Nueva Rendición de Gastos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Descripción de la rendición") },
                placeholder = { Text("ej. Visita técnica Concepción / Traslados terreno") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ChoiceDropdown(
                label = "Área / Centro de costo responsable",
                selected = selectedCenter,
                options = costCenterOptions,
                onValue = { selectedCenter = it }
            )

            Text(
                text = "Los centros de costo mantienen la compatibilidad con el sistema de trazabilidad local.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )

            Button(
                onClick = { onCreate(title, selectedCenter) },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Crear Rendición", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            TextButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver")
            }
        }
    }
}
