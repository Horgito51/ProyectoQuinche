package com.example.proyectoquinche.ui.features.asistencia

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.ui.compose.BrandBlue
import com.example.proyectoquinche.ui.compose.BrandBlueSoft
import com.example.proyectoquinche.ui.compose.BrandGoldSoft
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

private val BotonInactivo = Color(0xFFF3F5F4)
private val TextoBotonInactivo = Color(0xFF718079)

/** Control de asistencia de un evento: Asiste / Atraso / Falta por comunero y guardado fijo abajo. */
@Composable
fun AsistenciaScreen(vm: AsistenciaViewModel = viewModel(factory = AsistenciaViewModel.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    val q by vm.busqueda.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    val justificacion by vm.justificacion.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.mensajes.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (s.puedeEditar && !s.cargando) BarraGuardar(s, guardando, vm::guardar)
        }
    ) { inner ->
        if (s.cargando) {
            Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text("Control de asistencia", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                    Text(
                        if (s.puedeEditar) "Registre la participación de comuneros" else "Consulta de la participación de comuneros",
                        color = BrandMuted, fontSize = 12.sp
                    )
                }
            }
            s.evento?.let { evento -> item { TarjetaEvento(evento) } }
            item {
                ResumenAsistencia(
                    s.asisten, s.atrasos, s.faltas, s.justificados,
                    Modifier.fillMaxWidth().padding(vertical = 6.dp), centrado = true
                )
            }
            item {
                OutlinedTextField(
                    q, vm::onBusquedaChanged, Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar comunero") },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = BrandMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
                )
            }
            if (s.filas.isEmpty()) {
                item {
                    Text(
                        if (s.total == 0) "No hay comuneros activos registrados." else "Ningún comunero coincide con la búsqueda.",
                        Modifier.fillMaxWidth().padding(20.dp), color = BrandMuted, fontSize = 12.sp
                    )
                }
            }
            itemsIndexed(s.filas, key = { _, f -> f.fila.comuneroId }) { index, fila ->
                FilaAsistencia(index, fila, s.puedeEditar, { vm.abrirDetalle(fila.fila) }) { vm.marcar(fila.fila, it) }
            }
            if (s.puedeEditar) item { NotaGuardadoLocal() }
        }
    }

    justificacion?.let { JustificacionDialog(it, onJustificar = vm::justificar, onCerrar = vm::cerrarDetalle) }
}

@Composable
private fun TarjetaEvento(evento: EventoResumen) {
    Column {
        Text("Evento", color = BrandNavy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BrandLine),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                CalendarioBox(evento.fecha)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(evento.descripcion ?: evento.tipoEvento.etiqueta(), fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 13.sp)
                    Text("${evento.tipoEvento.etiqueta()} · ${formatoFechaHora(evento.fecha)}", color = BrandMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun FilaAsistencia(
    index: Int,
    control: FilaControl,
    puedeEditar: Boolean,
    onDetalle: () -> Unit,
    onMarcar: (EstadoAsistencia) -> Unit
) {
    val fila = control.fila
    val (fondoInicial, textoInicial) = when (index % 3) {
        1 -> BrandBlueSoft to BrandBlue
        2 -> BrandGoldSoft to TextoDorado
        else -> BrandGreenSoft to BrandGreen
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BrandLine),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(11.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onDetalle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(36.dp).background(fondoInicial, CircleShape), contentAlignment = Alignment.Center) {
                    Text(fila.nombres.take(1) + fila.apellidos.take(1), color = textoInicial, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(fila.nombreCompleto, fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(fila.codigoComunero, if (control.sinGuardar) "Sin guardar" else null).joinToString(" · "),
                        color = if (control.sinGuardar) TextoDorado else BrandMuted, fontSize = 11.sp
                    )
                }
                fila.multaImporte?.let { Etiqueta("Multa ${formatoMonto(it)}", FondoRojo, TextoRojo) }
                if (control.estado == EstadoAsistencia.JUSTIFICADO) {
                    Spacer(Modifier.width(5.dp))
                    EstadoAsistencia.JUSTIFICADO.colores().let { Etiqueta("Justificado", it.fondo, it.texto) }
                }
                if (fila.asistenciaId != null) {
                    Icon(Icons.Default.ChevronRight, "Ver detalle", tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(EstadoAsistencia.ASISTE, EstadoAsistencia.ATRASO, EstadoAsistencia.FALTA).forEach { estado ->
                    BotonEstado(estado, control.estado == estado, puedeEditar, Modifier.weight(1f)) { onMarcar(estado) }
                }
            }
        }
    }
}

@Composable
private fun BotonEstado(estado: EstadoAsistencia, seleccionado: Boolean, habilitado: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colores = estado.colores()
    Row(
        modifier
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (seleccionado) colores.fondo else BotonInactivo)
            .clickable(enabled = habilitado, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val color = if (seleccionado) colores.texto else TextoBotonInactivo
        when (estado) {
            EstadoAsistencia.ASISTE -> Icon(Icons.Default.Check, null, tint = color, modifier = Modifier.size(16.dp))
            EstadoAsistencia.FALTA -> Icon(Icons.Default.Close, null, tint = color, modifier = Modifier.size(16.dp))
            else -> Unit
        }
        Spacer(Modifier.width(3.dp))
        Text(estado.etiqueta, color = color, fontSize = 11.sp, fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
internal fun Etiqueta(texto: String, fondo: Color, color: Color) {
    Text(
        texto,
        Modifier.background(fondo, RoundedCornerShape(15.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
        color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold
    )
}

@Composable
private fun NotaGuardadoLocal() {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).background(BrandBlueSoft, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Check, null, tint = BrandBlue, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(9.dp))
        Column {
            Text("Guardado local activo", color = BrandBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Puede continuar aunque pierda la conexión.", color = BrandBlue, fontSize = 11.sp)
        }
    }
}

@Composable
private fun BarraGuardar(s: AsistenciaUiState, guardando: Boolean, onGuardar: () -> Unit) {
    Surface(color = Color.White) {
        Column {
            HorizontalDivider(color = BrandLine)
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Button(onGuardar, Modifier.fillMaxWidth().height(50.dp), enabled = !guardando, shape = RoundedCornerShape(11.dp)) {
                    if (guardando) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Guardar asistencia", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    buildString {
                        append("${s.marcados} de ${s.total} registros completados")
                        if (s.cambiosSinGuardar > 0) {
                            append(if (s.cambiosSinGuardar == 1) " · 1 cambio sin guardar" else " · ${s.cambiosSinGuardar} cambios sin guardar")
                        }
                    },
                    color = BrandMuted, fontSize = 11.sp
                )
            }
        }
    }
}
