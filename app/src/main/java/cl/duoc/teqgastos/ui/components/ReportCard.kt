package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.Report

@Composable
fun ReportCard(
    report: Report,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(report.description, fontWeight = FontWeight.Bold)
            Text("${report.center} · ${report.state}")
            Text(
                "Técnico: ${report.owner}",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
