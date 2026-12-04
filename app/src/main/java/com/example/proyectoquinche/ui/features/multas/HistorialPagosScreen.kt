package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.PagoResumen
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Historial de pagos de multas con filtro por fechas, texto y estado de sincronización. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialPagosScreen(
    onAbrir: (String) -> Unit,
    vm: HistorialPagosViewModel = viewModel(factory = HistorialPagosViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val q by vm.busqueda.collectAsStateWithLifecycle()
    /** "desde", "hasta" o null. */
    var calendario by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Historial de pagos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                Text(
                    listOfNotNull(s.comunero, if (s.totalPagos == 1) "1 pago registrado" else "${s.totalPagos} pagos registrados").joinToString(" · "),
                    color = BrandMuted, fontSize = 12.sp
                )
            }
        }
        item {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF126742))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("TOTAL COBRADO", color = Color.White.copy(.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(Dinero.formato(s.total), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text(
                        (if (s.pagos.size == 1) "1 pago" else "${s.pagos.size} pagos") + " · " + rango(s.desde, s.hasta),
                        color = Color.White.copy(.8f), fontSize = 11.sp
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectorFecha("Desde", s.desde, Modifier.weight(1f), { calendario = "desde" }) { vm.onDesdeSelected(null) }
                SelectorFecha("Hasta", s.hasta, Modifier.weight(1f), { calendario = "hasta" }) { vm.onHastaSelected(null) }
            }
        }
        item {
            OutlinedTextField(
                q, vm::onBusquedaChanged, Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar comunero o concepto") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = BrandMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(!s.soloPendientes, { vm.onSoloPendientesChanged(false) }, { Text("Todos") })
                FilterChip(s.soloPendientes, { vm.onSoloPendientesChanged(true) }, { Text("Por sincronizar ${s.pendientes}") })
            }
        }
        when {
            s.cargando -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            s.pagos.isEmpty() -> item {
                Text(
                    if (s.totalPagos == 0) "Aún no hay pagos registrados." else "No hay pagos que coincidan con los filtros.",
                    Modifier.fillMaxWidth().padding(24.dp), color = BrandMuted
                )
            }
            else -> item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, BrandLine),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column {
                        s.pagos.forEachIndexed { i, pago ->
                            PagoFila(pago) { onAbrir(pago.movimientoId) }
                            if (i < s.pagos.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                        }
                    }
                }
            }
        }
    }

    calendario?.let { cual ->
        val actual = if (cual == "desde") s.desde else s.hasta
        val inicial = actual?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val estado = rememberDatePickerState(initialSelectedDateMillis = inicial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { calendario = null },
            confirmButton = {
                TextButton({
                    estado.selectedDateMillis?.let {
                        val fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (cual == "desde") vm.onDesdeSelected(fecha) else vm.onHastaSelected(fecha)
                    }
                    calendario = null
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton({ calendario = null }) { Text("Cancelar") } }
        ) { DatePicker(estado) }
    }
}

private fun rango(desde: String?, hasta: String?): String = when {
    desde == null && hasta == null -> "todas las fechas"
    desde != null && hasta != null -> "del ${formatoDia(desde)} al ${formatoDia(hasta)}"
    desde != null -> "desde el ${formatoDia(desde)}"
    else -> "hasta el ${formatoDia(requireNotNull(hasta))}"
}

@Composable
private fun SelectorFecha(label: String, valor: String?, modifier: Modifier, onAbrir: () -> Unit, onLimpiar: () -> Unit) {
    Row(
        modifier
            .clickable(onClick = onAbrir)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BrandLine),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarMonth, null, tint = BrandMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, color = BrandMuted, fontSize = 10.sp)
                    Text(valor?.let(::formatoDia) ?: "Cualquiera", color = BrandNavy, fontSize = 13.sp)
                }
                if (valor != null) {
                    Icon(Icons.Default.Close, "Quitar fecha", tint = BrandMuted, modifier = Modifier.size(18.dp).clickable(onClick = onLimpiar))
                }
            }
        }
    }
}

@Composable
private fun PagoFila(pago: PagoResumen, onAbrir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(pago.nombreCompleto, fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pago.concepto, color = BrandNavy, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    formatoDiaHora(pago.fecha),
                    if (pago.multasCubiertas == 1) "1 multa" else "${pago.multasCubiertas} multas",
                    pago.registradoPorNombre?.let { "por $it" }
                ).joinToString(" · "),
                color = BrandMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(Dinero.formato(pago.monto), fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp)
            if (pago.pendiente) EtiquetaPorSincronizar()
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
    }
}
