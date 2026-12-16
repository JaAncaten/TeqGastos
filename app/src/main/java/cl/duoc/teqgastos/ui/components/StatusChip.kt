package cl.duoc.teqgastos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.ui.theme.*

/**
 * Chip discreto de estado con esquinas redondeadas y colores diferenciados.
 */
@Composable
fun StatusChip(state: String, modifier: Modifier = Modifier) {
    val (label, containerColor, textColor) = when (state.uppercase()) {
        "BORRADOR" -> Triple("Borrador", StatusGrayContainer, StatusGrayDark)
        "ENVIO_PENDIENTE" -> Triple("Envío pendiente", StatusAmberContainer, StatusAmberDark)
        "PENDIENTE_JEFATURA" -> Triple("Pendiente Jefatura", StatusAmberContainer, StatusAmberDark)
        "APROBADO_JEFATURA" -> Triple("Aprobado Jefatura", StatusGreenContainer, StatusGreenDark)
        "APROBADO_FINANZAS" -> Triple("Aprobado Finanzas", StatusGreenContainer, StatusGreenDark)
        "OBSERVADO" -> Triple("Observado", StatusAmberContainer, StatusAmberDark)
        "RECHAZADO" -> Triple("Rechazado", StatusRedContainer, StatusRedDark)
        else -> Triple(state, StatusGrayContainer, StatusGrayDark)
    }

    Box(
        modifier = modifier
            .background(color = containerColor, shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
