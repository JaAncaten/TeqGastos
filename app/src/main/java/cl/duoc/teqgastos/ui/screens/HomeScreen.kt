package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.DemoUser
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.components.ReportCard

@Composable
fun HomeScreen(
    reports: List<Report>,
    user: DemoUser,
    onCreateNewReport: () -> Unit,
    onSelectReport: (Report) -> Unit
) {
    Text("Rendiciones", style = MaterialTheme.typography.titleLarge)
    if (user.rol == "TECNICO") {
        Button(onClick = onCreateNewReport) { Text("+ Nueva rendición") }
    }

    val filteredReports = reports.filter { r ->
        user.rol == "TECNICO" ||
                (user.rol == "JEFATURA" && r.state in listOf("PENDIENTE_JEFATURA", "APROBADO_JEFATURA", "RECHAZADO", "OBSERVADO")) ||
                (user.rol == "FINANZAS" && r.state in listOf("APROBADO_JEFATURA", "APROBADO_FINANZAS"))
    }

    if (filteredReports.isEmpty()) {
        Text("No hay rendiciones registradas.")
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            items = filteredReports,
            key = { it.id }
        ) { report ->
            ReportCard(
                report = report,
                onClick = { onSelectReport(report) }
            )
        }
    }
}
