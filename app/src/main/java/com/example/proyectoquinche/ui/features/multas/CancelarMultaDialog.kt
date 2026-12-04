package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/**
 * Cancelación de una multa en dos pasos: motivo obligatorio y confirmación.
 * La multa no se borra: queda registrada como cancelada con su motivo.
 */
@Composable
fun CancelarMultaDialog(
    detalle: MultaDetalle,
    ui: CancelacionUi,
    onMotivoChanged: () -> Unit,
    onConfirmar: (String) -> Unit,
    onCerrar: () -> Unit
) {
    var motivo by rememberSaveable(detalle.multaId) { mutableStateOf("") }
    var confirmando by rememberSaveable(detalle.multaId) { mutableStateOf(false) }
    // Un error del repositorio devuelve al paso del motivo.
    if (ui.error != null && confirmando) confirmando = false

    AlertDialog(
        onDismissRequest = { if (!ui.procesando) onCerrar() },
        title = { Text(if (confirmando) "Confirmar cancelación" else "Cancelar multa", color = BrandNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirmando) {
                    Text(
                        "¿Desea cancelar la multa de ${Dinero.formato(detalle.importe)} de ${detalle.nombreCompleto} " +
                            "por \"${detalle.motivo}\"? Dejará de sumar a su deuda. La multa no se borra: " +
                            "quedará registrada como cancelada con este motivo.",
                        fontSize = 14.sp
                    )
                    Text("Motivo: ${motivo.trim()}", color = BrandMuted, fontSize = 13.sp)
                } else {
                    Text(
                        "${detalle.nombreCompleto} · ${detalle.motivo} · ${Dinero.formato(detalle.importe)}",
                        color = BrandMuted, fontSize = 13.sp
                    )
                    OutlinedTextField(
                        motivo,
                        { motivo = it; onMotivoChanged() },
                        Modifier.fillMaxWidth(),
                        label = { Text("Motivo de la cancelación *") },
                        placeholder = { Text("Ej. Error en el registro") },
                        minLines = 2,
                        isError = ui.error != null,
                        supportingText = { Text(ui.error ?: "${motivo.length}/$MAX_MOTIVO") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                {
                    if (confirmando) onConfirmar(motivo) else if (motivo.isNotBlank()) confirmando = true
                },
                enabled = !ui.procesando && motivo.isNotBlank() && motivo.length <= MAX_MOTIVO,
                colors = ButtonDefaults.buttonColors(containerColor = MultaTextoRojo)
            ) {
                if (ui.procesando) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(if (confirmando) "Sí, cancelar multa" else "Continuar")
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

private const val MAX_MOTIVO = 300
