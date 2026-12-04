package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Confirmación del pago: total, multas afectadas, concepto y deuda resultante. */
@Composable
fun ConfirmarPagoDialog(
    comunero: String,
    resumen: ResumenPago,
    guardando: Boolean,
    onConfirmar: () -> Unit,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        title = { Text("Confirmar pago", color = BrandNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$comunero entrega ${Dinero.formato(resumen.monto)}", fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 15.sp)
                Text("Concepto: ${resumen.concepto}", color = BrandMuted, fontSize = 12.sp)
                HorizontalDivider()
                resumen.lineas.forEach { l ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(l.motivo, color = BrandNavy, fontSize = 13.sp)
                            Text(
                                "${formatoDia(l.fechaEmision)} · " +
                                    if (l.cubreSaldo) "queda pagada" else "abono, queda ${Dinero.formato(l.saldoRestante)}",
                                color = if (l.cubreSaldo) BrandGreen else MultaTextoDorado, fontSize = 11.sp
                            )
                        }
                        Text(Dinero.formato(l.importe), fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 13.sp)
                    }
                }
                HorizontalDivider()
                Text("Deuda después del pago: ${Dinero.formato(resumen.deudaResultante)}", color = BrandNavy, fontSize = 13.sp)
                Text(
                    "Se guardará en este dispositivo y se registrará en caja como \"Multa pagada\" al sincronizar.",
                    color = BrandMuted, fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            Button(onConfirmar, enabled = !guardando) {
                if (guardando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Registrar pago")
            }
        },
        dismissButton = { TextButton(onCerrar, enabled = !guardando) { Text("Volver") } }
    )
}
