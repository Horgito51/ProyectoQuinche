package com.example.proyectoquinche.ui.features.multas

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.LineaPago
import com.example.proyectoquinche.domain.model.PagoDetalle
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Detalle de un pago: datos del movimiento, multas cubiertas y comprobante para compartir. */
@Composable
fun PagoDetalleScreen(
    onAbrirMulta: (String) -> Unit,
    vm: PagoDetalleViewModel = viewModel(factory = PagoDetalleViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val d = s.detalle
    when {
        s.cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        d == null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("El pago ya no está en este dispositivo.", color = BrandMuted)
        }
        else -> Contenido(d, s.numero, onAbrirMulta) {
            vm.textoComprobante()?.let { texto ->
                val envio = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Comprobante de pago ${s.numero}")
                    putExtra(Intent.EXTRA_TEXT, texto)
                }
                context.startActivity(Intent.createChooser(envio, "Compartir comprobante"))
            }
        }
    }
}

@Composable
private fun Contenido(d: PagoDetalle, numero: String, onAbrirMulta: (String) -> Unit, onCompartir: () -> Unit) {
    val p = d.pago
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(BrandGreenSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Payments, null, tint = BrandGreen)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(Dinero.formato(p.monto), fontSize = 26.sp, fontWeight = FontWeight.Black, color = BrandNavy)
                    Text(p.concepto, color = BrandMuted, fontSize = 12.sp)
                }
                if (p.pendiente) EtiquetaPorSincronizar()
            }
        }
        item {
            Tarjeta {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Dato("Fecha", formatoDiaHora(p.fecha))
                    Dato("Comunero", listOfNotNull(p.nombreCompleto, p.codigoComunero).joinToString(" · "))
                    Dato("Recibido por", p.registradoPorNombre ?: "No disponible")
                    Dato("Comprobante N.º", numero)
                    Dato("Caja", "Ingreso · Multa pagada" + if (p.pendiente) " (pendiente de envío)" else "", ultimo = true)
                }
            }
        }
        item {
            Text("MULTAS CUBIERTAS · ${d.lineas.size}", color = BrandMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        item {
            Tarjeta {
                Column {
                    d.lineas.forEachIndexed { i, linea ->
                        LineaFila(linea) { onAbrirMulta(linea.multaId) }
                        if (i < d.lineas.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                    }
                }
            }
        }
        item {
            Button(onCompartir, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(11.dp)) {
                Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Compartir comprobante", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LineaFila(linea: LineaPago, onAbrir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = linea.multaDisponible, onClick = onAbrir)
            .padding(start = 16.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(linea.motivo ?: "Multa no disponible en el dispositivo", color = BrandNavy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            linea.fechaEmision?.let { Text("Emitida el ${formatoDia(it)}", color = BrandMuted, fontSize = 11.sp) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Dinero.formato(linea.importeAplicado), color = BrandNavy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            linea.estadoActual?.let { EtiquetaEstadoPago(it) }
        }
        if (linea.multaDisponible) Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Tarjeta(content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BrandLine),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) { content() }
}

@Composable
private fun Dato(label: String, valor: String, ultimo: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(label, color = BrandMuted, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(valor, color = BrandNavy, fontSize = 14.sp)
    }
    if (!ultimo) HorizontalDivider(color = Color(0xFFEDF0EF))
}
