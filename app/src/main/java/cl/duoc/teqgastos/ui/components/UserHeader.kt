package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.DemoUser
import cl.duoc.teqgastos.model.demoUsers

@Composable
fun DemoUserSelector(onSelectUser: (DemoUser) -> Unit) {
    Column {
        Spacer(Modifier.height(22.dp))
        Text(
            "Seleccionar perfil de demostración",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(12.dp))
        demoUsers.forEach { demo ->
            OutlinedButton(
                onClick = { onSelectUser(demo) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("${demo.nombre} · ${demo.rol}") }
        }
        Text(
            "Los permisos de esta demostración funcionan en la interfaz local. No sustituye autenticación ni autorización del servidor.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun UserNavigationHeader(
    user: DemoUser,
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
            TextButton(onClick = onLogout) { Text("Cambiar") }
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
