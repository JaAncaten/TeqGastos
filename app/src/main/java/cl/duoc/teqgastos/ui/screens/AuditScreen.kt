package cl.duoc.teqgastos.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.AuditEvent
import java.util.Date

@Composable
fun AuditScreen(auditEvents: List<AuditEvent>) {
    Text("Historial local de auditoría", style = MaterialTheme.typography.titleLarge)
    LazyColumn {
        items(items = auditEvents) { item ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
            ) {
                Column(Modifier.padding(8.dp)) {
                    Text(item.detail)
                    Text(
                        "${item.actor} · ${Date(item.time)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
