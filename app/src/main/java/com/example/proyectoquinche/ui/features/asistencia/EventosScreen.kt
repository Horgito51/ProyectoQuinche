package com.example.proyectoquinche.ui.features.asistencia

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.ui.compose.BrandBlueSoft
import com.example.proyectoquinche.ui.compose.BrandBlue
import com.example.proyectoquinche.ui.compose.BrandGoldSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Listado de eventos con filtro por tipo, buscador y contadores de asistencia. */
@Composable
fun EventosScreen(
    onNuevo: () -> Unit,
    onEditar: (String) -> Unit,
    onAbrir: (String) -> Unit,
    vm: EventosViewModel = viewModel(factory = EventosViewModel.Factory)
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
                    Text("Eventos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                    Text(if (s.total == 1) "1 evento registrado" else "${s.total} eventos registrados", color = BrandMuted, fontSize = 12.sp)
                }
                if (s.puedeEditar) {
                    Button(onNuevo, shape = RoundedCornerShape(9.dp)) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(5.dp))
                        Text("Nuevo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                q, vm::onBusquedaChanged, Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar por descripción, tipo o fecha") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = BrandMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(s.filtro == null, { vm.onFiltroChanged(null) }, { Text("Todos ${s.total}") })
                TipoEvento.entries.forEach { tipo ->
                    FilterChip(s.filtro == tipo, { vm.onFiltroChanged(tipo) }, { Text("${tipo.etiqueta} ${s.totalPorTipo[tipo] ?: 0}") })
                }
            }
        }
        item {
            Text("LISTADO DE EVENTOS · ${s.eventos.size}", color = BrandMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
        when {
            s.cargando -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            s.eventos.isEmpty() -> item { SinEventos(hayEventos = s.total > 0) }
            else -> item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, BrandLine),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column {
                        s.eventos.forEachIndexed { index, evento ->
                            EventoFila(evento, s.puedeEditar, { onAbrir(evento.eventoId) }, { onEditar(evento.eventoId) })
                            if (index < s.eventos.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventoFila(evento: EventoResumen, puedeEditar: Boolean, onAbrir: () -> Unit, onEditar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CalendarioBox(evento.fecha)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    evento.descripcion ?: evento.tipoEvento.etiqueta(),
                    Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (evento.syncStatus != SyncStatus.SYNCED) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Por sincronizar",
                        Modifier.background(BrandGoldSoft, RoundedCornerShape(15.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                        color = TextoDorado, fontSize = 9.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            Text("${evento.tipoEvento.etiqueta()} · ${formatoFechaHora(evento.fecha)}", color = BrandMuted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            if (evento.registrados == 0) {
                Text("Sin asistencia registrada", color = BrandMuted, fontSize = 11.sp)
            } else {
                ResumenAsistencia(evento.asisten, evento.atrasos, evento.faltas, evento.justificados)
            }
        }
        if (puedeEditar) {
            IconButton(onEditar, Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, "Editar evento", tint = BrandMuted, modifier = Modifier.size(18.dp))
            }
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SinEventos(hayEventos: Boolean) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BrandLine),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(BrandBlueSoft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.CalendarMonth, null, tint = BrandBlue)
            }
            Spacer(Modifier.height(8.dp))
            Text(if (hayEventos) "No hay eventos que coincidan" else "Aún no hay eventos", fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp)
            Text(
                if (hayEventos) "Pruebe con otra búsqueda o tipo." else "Los eventos registrados aparecerán aquí.",
                color = BrandMuted, fontSize = 11.sp
            )
        }
    }
}
