package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Ficha de una multa: comunero, regla, importes y origen. Solo lectura. */
@Composable
fun MultaDetalleScreen(vm: MultaDetalleViewModel = viewModel(factory = MultaDetalleViewModel.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d = s.detalle
    when {
        s.cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        d == null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("La multa ya no existe en este dispositivo.", color = BrandMuted)
        }
        else -> Contenido(d)
    }
}

@Composable
private fun Contenido(d: MultaDetalle) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(MultaFondoRojo, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = MultaTextoRojo)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.motivo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BrandNavy)
                    Text("Emitida el ${formatoDia(d.fechaEmision)}", color = BrandMuted, fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EtiquetaEstadoPago(d.estado)
                if (d.syncStatus != SyncStatus.SYNCED) EtiquetaPorSincronizar()
            }
        }
        item {
            Tarjeta {
                Row(Modifier.fillMaxWidth().padding(16.dp)) {
                    Importe("Valor", d.importe, BrandNavy, Modifier.weight(1f))
                    Importe("Abonado", d.abonado, BrandNavy, Modifier.weight(1f))
                    Importe("Saldo", d.saldo, if (d.saldo > 0) MultaTextoRojo else BrandNavy, Modifier.weight(1f))
                }
            }
        }
        item {
            Tarjeta {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Dato("Comunero", d.nombreCompleto)
                    Dato("Código", d.codigoComunero ?: "Sin código")
                    Dato("Regla", "${d.motivo} · valor referencial ${Dinero.formato(d.valorReferencial)}")
                    Dato("Origen", origen(d), ultimo = true)
                }
            }
        }
    }
}

private fun origen(d: MultaDetalle): String {
    val o = d.origen ?: return "Registrada manualmente por la tesorería"
    val evento = listOfNotNull(
        o.eventoTipo?.etiqueta ?: "Evento",
        o.eventoFecha?.let(::formatoDiaHora)
    ).joinToString(" · ")
    val estado = o.estadoAsistencia?.etiqueta?.let { " ($it)" }.orEmpty()
    return "Generada automáticamente: $evento$estado" + (o.eventoDescripcion?.let { "\n$it" } ?: "")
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
private fun Importe(label: String, centavos: Long, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = BrandMuted, fontSize = 11.sp)
        Text(Dinero.formato(centavos), color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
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
