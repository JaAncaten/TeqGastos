package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.User
import cl.duoc.teqgastos.ui.theme.PetroleumBlueDark
import cl.duoc.teqgastos.ui.theme.PetroleumBluePrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary

/**
 * Menú de navegación lateral por roles (Pantalla 12).
 */
@Composable
fun AppDrawerContent(
    user: User?,
    currentScreen: String,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            // Encabezado del usuario
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PetroleumBluePrimary)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .background(PetroleumBlueDark, shape = CircleShape)
                    ) {
                        Text(
                            text = user?.nombre?.take(1)?.uppercase() ?: "U",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = user?.nombre ?: "Usuario TeqGastos",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = user?.email ?: "",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )

                    StatusChip(state = user?.rol ?: "TECNICO")
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "MENÚ PRINCIPAL",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                )

                NavigationDrawerItem(
                    label = { Text("🏠 Inicio", fontWeight = FontWeight.SemiBold) },
                    selected = currentScreen == "home",
                    onClick = {
                        onNavigate("home")
                        onCloseDrawer()
                    }
                )

                when (user?.rol) {
                    "TECNICO" -> {
                        NavigationDrawerItem(
                            label = { Text("📋 Mis Rendiciones", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "my_reports",
                            onClick = {
                                onNavigate("my_reports")
                                onCloseDrawer()
                            }
                        )
                        NavigationDrawerItem(
                            label = { Text("➕ Nueva Rendición", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "create",
                            onClick = {
                                onNavigate("create")
                                onCloseDrawer()
                            }
                        )
                    }

                    "JEFATURA" -> {
                        NavigationDrawerItem(
                            label = { Text("⏳ Rendiciones Pendientes", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "pending_reports",
                            onClick = {
                                onNavigate("pending_reports")
                                onCloseDrawer()
                            }
                        )
                    }

                    "FINANZAS" -> {
                        NavigationDrawerItem(
                            label = { Text("💳 Registrar Pago", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "payments",
                            onClick = {
                                onNavigate("payments")
                                onCloseDrawer()
                            }
                        )
                        NavigationDrawerItem(
                            label = { Text("📄 Exportar al ERP", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "export",
                            onClick = {
                                onNavigate("export")
                                onCloseDrawer()
                            }
                        )
                        NavigationDrawerItem(
                            label = { Text("📜 Auditoría del Sistema", fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen == "audit",
                            onClick = {
                                onNavigate("audit")
                                onCloseDrawer()
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            PaddingValues(12.dp).let {
                Box(modifier = Modifier.padding(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            onCloseDrawer()
                            onLogout()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🚪 Cerrar sesión", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
