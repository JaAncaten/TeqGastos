package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.ui.theme.TextPrimary
import cl.duoc.teqgastos.ui.theme.TextSecondary
import cl.duoc.teqgastos.utils.money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Elemento de lista limpio para rendiciones de gastos.
 */
@Composable
fun ReportListItem(
    report: Report,
    totalAmount: Long = 0L,
    onClick: () -> Unit
) {
    val formattedDate = try {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(report.createdAt))
    } catch (_: Exception) {
        ""
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = report.description,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(state = report.state)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Área/Centro: ${report.center} · $formattedDate",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                if (totalAmount > 0) {
                    Text(
                        text = money(totalAmount),
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
