package com.example.proyectoquinche.ui.features.multas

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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.example.proyectoquinche.domain.model.PagoAplicado
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Ficha de una multa: comunero, regla, importes, origen y cancelación. */
@Composable
fun MultaDetalleScreen(
    onRegistrarPago: (comuneroId: String, multaId: String) -> Unit = { _, _ -> },
    onAbrirPago: (movimientoId: String) -> Unit = {},
    vm: MultaDetalleViewModel = viewModel(factory = MultaDetalleViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val cancelacion by vm.cancelacion.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.mensajes.collect { snackbar.showSnackbar(it) } }

    val d = s.detalle
    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when {
                s.cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                d == null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("La multa ya no existe en este dispositivo.", color = BrandMuted)
                }
                else -> Contenido(d, s.puedeCancelar, vm::abrirCancelacion, s.puedeCobrar, { onRegistrarPago(d.comuneroId, d.multaId) }, onAbrirPago)
            }
        }
    }

    val ui = cancelacion
    if (d != null && ui != null) {
        CancelarMultaDialog(d, ui, vm::limpiarErrorMotivo, vm::cancelar, vm::cerrarCancelacion)
    }
}

@Composable
private fun Contenido(
    d: MultaDetalle,
    puedeCancelar: Boolean,
    onCancelar: () -> Unit,
    puedeCobrar: Boolean,
    onCobrar: () -> Unit,
    onAbrirPago: (String) -> Unit
) {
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
        d.cancelacion?.let { c ->
            item {
                Column(
                    Modifier.fillMaxWidth().background(MultaFondoGris, RoundedCornerShape(12.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("Multa cancelada", fontWeight = FontWeight.Bold, color = MultaTextoGris, fontSize = 14.sp)
                    Text("Motivo: ${c.motivo}", color = MultaTextoGris, fontSize = 13.sp)
                    Text(
                        listOfNotNull(formatoDiaHora(c.fecha), c.registradoPorNombre?.let { "por $it" }).joinToString(" · ") +
                            if (c.syncStatus != SyncStatus.SYNCED) " · por sincronizar" else "",
                        color = MultaTextoGris, fontSize = 11.sp
                    )
                }
            }
        }
        item {
            Tarjeta {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Dato("Comunero", d.nombreCompleto)
                    Dato("Código", d.codigoComunero ?: "Sin código")
                    Dato("Deuda total del comunero", Dinero.formato(d.deudaComunero))
                    Dato("Regla", "${d.motivo} · valor referencial ${Dinero.formato(d.valorReferencial)}")
                    Dato("Origen", origen(d), ultimo = true)
                }
            }
        }
        item {
            Text(
                "PAGOS APLICADOS · ${d.pagos.size}",
                color = BrandMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
            )
        }
        item {
            Tarjeta {
                if (d.pagos.isEmpty()) {
                    Text("Esta multa no tiene pagos registrados.", Modifier.padding(16.dp), color = BrandMuted, fontSize = 13.sp)
                } else {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        d.pagos.forEachIndexed { i, pago -> PagoFila(pago, ultimo = i == d.pagos.lastIndex) { onAbrirPago(pago.movimientoId) } }
                    }
                }
            }
        }
        if (puedeCobrar) {
            item {
                Button(onCobrar, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(11.dp)) {
                    Icon(Icons.Default.Payments, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Registrar pago", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (puedeCancelar) {
            item {
                OutlinedButton(
                    onCancelar,
                    Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, MultaTextoRojo),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MultaTextoRojo)
                ) {
                    Icon(Icons.Default.Block, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cancelar multa", fontWeight = FontWeight.Bold)
                }
            }
        } else if (!d.cancelada && d.abonado > 0) {
            item {
                Text("Esta multa ya tiene abonos y no se puede cancelar.", color = BrandMuted, fontSize = 11.sp)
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
private fun PagoFila(pago: PagoAplicado, ultimo: Boolean, onAbrir: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(pago.concepto, color = BrandNavy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                listOfNotNull(formatoDiaHora(pago.fecha), pago.registradoPorNombre?.let { "por $it" }).joinToString(" · "),
                color = BrandMuted, fontSize = 11.sp
            )
            if (pago.cubreVariasMultas) {
                Text("Parte de un pago de ${Dinero.formato(pago.montoTotal)}", color = BrandMuted, fontSize = 11.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Dinero.formato(pago.importeAplicado), color = BrandNavy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (pago.syncStatus != SyncStatus.SYNCED) EtiquetaPorSincronizar()
        }
    }
    if (!ultimo) HorizontalDivider(color = Color(0xFFEDF0EF))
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
