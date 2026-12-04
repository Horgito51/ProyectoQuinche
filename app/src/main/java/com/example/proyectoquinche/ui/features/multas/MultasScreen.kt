package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.EstadoPagoMulta
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.ui.compose.BrandGoldSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Listado de multas con buscador y filtro por estado de pago. */
@Composable
fun MultasScreen(
    onNueva: () -> Unit,
    onAbrir: (String) -> Unit,
    onDeudores: () -> Unit = {},
    onRevisar: () -> Unit = {},
    /** Solo en el listado de un comunero. */
    onRegistrarPago: (comuneroId: String) -> Unit = {},
    /** Historial de pagos (del comunero si el listado es de uno solo). */
    onHistorial: (comuneroId: String?) -> Unit = {},
    vm: MultasViewModel = viewModel(factory = MultasViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val q by vm.busqueda.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.comunero ?: "Multas", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                    Text(if (s.total == 1) "1 multa registrada" else "${s.total} multas registradas", color = BrandMuted, fontSize = 12.sp)
                }
                val comuneroId = vm.comuneroId
                if (s.puedeEditar && comuneroId == null) {
                    Button(onNueva, shape = RoundedCornerShape(9.dp)) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(5.dp))
                        Text("Nueva", fontWeight = FontWeight.Bold)
                    }
                }
                if (s.puedeEditar && comuneroId != null && s.resumen.total > 0) {
                    Button({ onRegistrarPago(comuneroId) }, shape = RoundedCornerShape(9.dp)) {
                        Icon(Icons.Default.Payments, null)
                        Spacer(Modifier.width(5.dp))
                        Text("Registrar pago", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            ResumenDeudaCard(
                total = s.resumen.total,
                comuneros = s.resumen.comunerosConDeuda,
                soloUnComunero = vm.comuneroId != null,
                onDeudores = onDeudores
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onHistorial(vm.comuneroId) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.History, null, tint = BrandNavy, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Historial de pagos", Modifier.weight(1f), color = BrandNavy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
            }
        }
        if (s.revisionesPendientes > 0 && vm.comuneroId == null) {
            item { AvisoRevisiones(s.revisionesPendientes, onRevisar) }
        }
        item {
            OutlinedTextField(
                q, vm::onBusquedaChanged, Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar comunero, motivo o fecha") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = BrandMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(s.filtro == null, { vm.onFiltroChanged(null) }, { Text("Todas ${s.total}") })
                EstadoPagoMulta.entries.forEach { estado ->
                    FilterChip(
                        s.filtro == estado,
                        { vm.onFiltroChanged(estado) },
                        { Text("${plural(estado)} ${s.totalPorEstado[estado] ?: 0}") }
                    )
                }
            }
        }
        item {
            Text("LISTADO DE MULTAS · ${s.multas.size}", color = BrandMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        when {
            s.cargando -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            s.multas.isEmpty() -> item { SinMultas(hayMultas = s.total > 0) }
            else -> item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, BrandLine),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column {
                        s.multas.forEachIndexed { index, multa ->
                            MultaFila(multa) { onAbrir(multa.multaId) }
                            if (index < s.multas.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                        }
                    }
                }
            }
        }
    }
}

private fun plural(estado: EstadoPagoMulta): String = when (estado) {
    EstadoPagoMulta.PENDIENTE -> "Pendientes"
    EstadoPagoMulta.PARCIAL -> "Parciales"
    EstadoPagoMulta.PAGADA -> "Pagadas"
    EstadoPagoMulta.CANCELADA -> "Canceladas"
}

/** Deuda total vigente (las multas canceladas no suman). */
@Composable
private fun ResumenDeudaCard(total: Long, comuneros: Int, soloUnComunero: Boolean, onDeudores: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF126742))
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (soloUnComunero) "DEUDA DEL COMUNERO" else "DEUDA PENDIENTE", color = Color.White.copy(.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(Dinero.formato(total), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
                if (!soloUnComunero) {
                    Text(
                        if (comuneros == 1) "1 comunero con deuda" else "$comuneros comuneros con deuda",
                        color = Color.White.copy(.8f), fontSize = 11.sp
                    )
                }
            }
            if (!soloUnComunero) {
                OutlinedButton(
                    onDeudores,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, Color.White.copy(.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) { Text("Deudores", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun AvisoRevisiones(cantidad: Int, onRevisar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(BrandGoldSoft, RoundedCornerShape(11.dp))
            .clickable(onClick = onRevisar)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.WarningAmber, null, tint = MultaTextoDorado)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (cantidad == 1) "1 cancelación por revisar" else "$cantidad cancelaciones por revisar",
                fontWeight = FontWeight.Bold, color = MultaTextoDorado, fontSize = 13.sp
            )
            Text("Multas regeneradas tras editar un evento", color = MultaTextoDorado, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MultaTextoDorado)
    }
}

@Composable
private fun MultaFila(multa: MultaResumen, onAbrir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    multa.nombreCompleto,
                    Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (multa.syncStatus != SyncStatus.SYNCED) {
                    Spacer(Modifier.width(6.dp))
                    EtiquetaPorSincronizar()
                }
            }
            Text(
                multa.motivo + if (multa.esManual) " · Manual" else "",
                color = BrandNavy, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(multa.codigoComunero, formatoDia(multa.fechaEmision)).joinToString(" · "),
                color = BrandMuted, fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(Dinero.formato(multa.importe), fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp)
            if (multa.estado == EstadoPagoMulta.PARCIAL || multa.excedente > 0) {
                Text(
                    if (multa.excedente > 0) "Excedente ${Dinero.formato(multa.excedente)}" else "Saldo ${Dinero.formato(multa.saldo)}",
                    color = MultaTextoDorado, fontSize = 10.sp
                )
            }
            Spacer(Modifier.height(3.dp))
            EtiquetaEstadoPago(multa.estado)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SinMultas(hayMultas: Boolean) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BrandLine),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(MultaFondoRojo, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = MultaTextoRojo)
            }
            Spacer(Modifier.height(8.dp))
            Text(if (hayMultas) "No hay multas que coincidan" else "Aún no hay multas", fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp)
            Text(
                if (hayMultas) "Pruebe con otra búsqueda o estado." else "Las multas registradas aparecerán aquí.",
                color = BrandMuted, fontSize = 11.sp
            )
        }
    }
}
