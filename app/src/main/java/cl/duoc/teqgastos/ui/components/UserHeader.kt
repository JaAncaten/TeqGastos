package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.User

@Composable
fun UserNavigationHeader(
    user: User,
    notice: String,
    onLogout: () -> Unit,
    onNavigate: (String) -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "${user.nombre} · ${user.rol}",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium
            )
            TextButton(onClick = onLogout) { Text("Cerrar sesión") }
        }
        Row {
            TextButton(onClick = { onNavigate("home") }) { Text("Inicio") }
            TextButton(onClick = { onNavigate("audit") }) { Text("Auditoría") }
            if (user.rol == "FINANZAS") {
                TextButton(onClick = { onNavigate("export") }) { Text("Exportar") }
            }
        }
        if (notice.isNotBlank()) {
            Text(
                notice,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
