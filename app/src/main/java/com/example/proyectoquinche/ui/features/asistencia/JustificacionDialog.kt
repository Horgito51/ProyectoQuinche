package com.example.proyectoquinche.ui.features.asistencia

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.usecase.MotivoMultaAutomatica
import com.example.proyectoquinche.ui.compose.BrandBlue
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/**
 * Detalle de una asistencia guardada. Si está en FALTA o ATRASO y la secretaria
 * puede editar, permite marcarla como JUSTIFICADO tras una confirmación.
 */
@Composable
fun JustificacionDialog(ui: JustificacionUi, onJustificar: () -> Unit, onCerrar: () -> Unit) {
    val detalle = ui.detalle
    val estado = detalle.estadoAsistencia
    var confirmando by rememberSaveable(detalle.asistenciaId) { mutableStateOf(false) }
    val multaEliminable = detalle.multas
        .filter { MotivoMultaAutomatica.from(it.motivo) != null }
        .sumOf { it.importeAplicado }

    AlertDialog(
        onDismissRequest = { if (!ui.procesando) onCerrar() },
        title = { Text(if (confirmando) "Confirmar justificación" else detalle.nombreCompleto, color = BrandNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirmando) {
                    Text(
                        buildString {
                            append("¿Desea marcar como justificado ")
                            append(if (estado == EstadoAsistencia.ATRASO) "el atraso" else "la falta")
                            append(" de ${detalle.nombreCompleto}?")
                            if (multaEliminable > 0) {
                                append(" La multa de ${formatoMonto(multaEliminable)} generada por esta asistencia se eliminará.")
                            }
                        },
                        fontSize = 14.sp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(detalle.codigoComunero ?: "Sin código", color = BrandMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        estado?.colores()?.let { Etiqueta(estado.etiqueta, it.fondo, it.texto) }
                    }
                    HorizontalDivider()
                    if (detalle.multas.isEmpty()) {
                        Text("Esta asistencia no tiene multas.", color = BrandMuted, fontSize = 13.sp)
                    } else {
                        detalle.multas.forEach { multa ->
                            Column {
                                Text(multa.motivo, fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 13.sp)
                                Text(
                                    "Valor ${formatoMonto(multa.importeAplicado)} · Abonado ${formatoMonto(multa.abonado)}",
                                    color = BrandMuted, fontSize = 12.sp
                                )
                            }
                        }
                    }
                    ui.bloqueo?.let {
                        Text(
                            it,
                            Modifier.fillMaxWidth().background(FondoRojo, RoundedCornerShape(10.dp)).padding(10.dp),
                            color = TextoRojo, fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (ui.puedeJustificar) {
                Button(
                    { if (confirmando) onJustificar() else confirmando = true },
                    enabled = !ui.procesando,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    if (ui.procesando) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text(if (confirmando) "Sí, justificar" else "Justificar")
                    }
                }
            }
        },
        dismissButton = {
            TextButton({ if (confirmando) confirmando = false else onCerrar() }, enabled = !ui.procesando) {
                Text(if (confirmando) "Volver" else "Cerrar")
            }
        }
    )
}
