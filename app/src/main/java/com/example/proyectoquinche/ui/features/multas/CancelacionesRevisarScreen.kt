package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.RevisionCancelacion
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/**
 * Cancelaciones de multas por atraso reiterado que quedaron sin multa porque el
 * módulo de eventos las regeneró ligadas a otra asistencia (cambio de fecha o tipo
 * de un evento). La tesorera decide a qué multa aplicarlas o descarta el aviso.
 */
@Composable
fun CancelacionesRevisarScreen(vm: CancelacionesRevisarViewModel = viewModel(factory = CancelacionesRevisarViewModel.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    val procesando by vm.procesando.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.mensajes.collect { snackbar.showSnackbar(it) } }

    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("Cancelaciones por revisar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                    Text(
                        "Al editar un evento, estas multas por atraso reiterado se volvieron a generar en otra asistencia. " +
                            "Elija a qué multa aplicar la cancelación o descarte el aviso.",
                        color = BrandMuted, fontSize = 12.sp
                    )
                }
            }
            when {
                s.cargando -> item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                s.revisiones.isEmpty() -> item {
                    Text("No hay cancelaciones por revisar.", Modifier.fillMaxWidth().padding(24.dp), color = BrandMuted)
                }
                else -> items(s.revisiones, key = { it.anulacionId }) { revision ->
                    RevisionCard(revision, s.puedeEditar && !procesando, vm::aplicar, vm::descartar)
                }
            }
        }
    }
}

@Composable
private fun RevisionCard(
    r: RevisionCancelacion,
    habilitado: Boolean,
    onAplicar: (String, String) -> Unit,
    onDescartar: (String) -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, BrandLine),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(r.nombreCompleto, fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 15.sp)
            Text(
                "Cancelada el ${formatoDiaHora(r.fecha)}" +
                    (r.eventoFecha?.let { " · evento original: ${TipoEvento.from(r.eventoTipo)?.etiqueta ?: "Evento"} del ${formatoDia(it)}" } ?: ""),
                color = BrandMuted, fontSize = 11.sp
            )
            Text("Motivo: ${r.motivo}", color = BrandNavy, fontSize = 13.sp)
            HorizontalDivider(color = Color(0xFFEDF0EF))
            Text("Aplicar a:", color = BrandMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            r.candidatas.forEach { multa ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(multa.motivo, color = BrandNavy, fontSize = 13.sp)
                        Text("${formatoDia(multa.fechaEmision)} · ${Dinero.formato(multa.importe)}", color = BrandMuted, fontSize = 11.sp)
                    }
                    OutlinedButton({ onAplicar(r.anulacionId, multa.multaId) }, enabled = habilitado, shape = RoundedCornerShape(9.dp)) {
                        Text("Aplicar", fontWeight = FontWeight.Bold)
                    }
                }
            }
            TextButton({ onDescartar(r.anulacionId) }, enabled = habilitado) {
                Text("Descartar aviso", color = MultaTextoRojo)
            }
        }
    }
}
