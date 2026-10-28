package cl.duoc.teqgastos.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.model.Expense
import cl.duoc.teqgastos.model.Report

@Composable
fun ExportScreen(
    approvedReports: List<Report>,
    getExpensesForReport: (String) -> List<Expense>,
    onLogExport: (Int) -> Unit,
    setNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) {
                try {
                    val rows = buildString {
                        append("rendicion_id;tecnico;centro_costo;categoria;monto_clp;medio_pago;fecha;proveedor\n")
                        approvedReports.forEach { r ->
                            getExpensesForReport(r.id).forEach { e ->
                                append(
                                    listOf(
                                        r.id,
                                        r.owner,
                                        r.center,
                                        e.category,
                                        e.converted.toString(),
                                        e.paymentMethod,
                                        e.expenseDate,
                                        e.provider
                                    ).joinToString(";") {
                                        it.replace(";", " ").replace("\n", " ")
                                    }
                                )
                                append('\n')
                            }
                        }
                    }
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()
                        ?.use { it.write(rows) } ?: error("No se pudo guardar")
                    onLogExport(approvedReports.size)
                    setNotice("CSV generado con ${approvedReports.size} rendiciones; el esquema ERP real está pendiente")
                } catch (e: Exception) {
                    setNotice(e.message ?: "Error exportando")
                }
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Exportación contable", style = MaterialTheme.typography.titleLarge)
        Text("${approvedReports.size} rendiciones aprobadas finalmente")
        Text("Formato CSV de demostración. No se ha recibido el contrato de columnas/códigos del ERP.")
        Button(onClick = { launcher.launch("teqgastos_aprobadas.csv") }) { Text("Exportar CSV") }
    }
}
