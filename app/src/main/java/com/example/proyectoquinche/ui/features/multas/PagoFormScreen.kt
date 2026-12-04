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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.model.CampoPago
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Registro de un pago o abono: monto recibido repartido entre las multas con saldo del comunero. */
@Composable
fun PagoFormScreen(
    onTerminar: () -> Unit,
    vm: PagoFormViewModel = viewModel(factory = PagoFormViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val monto by vm.monto.collectAsStateWithLifecycle()
    val errores by vm.errores.collectAsStateWithLifecycle()
    val resumen by vm.resumen.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.events.collect {
            when (it) {
                PagoFormEvent.Registrado -> onTerminar()
                is PagoFormEvent.Fallo -> snackbar.showSnackbar("No se pudo registrar: ${it.mensaje}")
            }
        }
    }

    val deuda = s.deuda
    when {
        s.cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        !s.puedeEditar -> Mensaje("Su rol no permite registrar pagos.")
        deuda == null || deuda.multas.isEmpty() -> Mensaje("El comunero no tiene multas con saldo pendiente.")
        else -> Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }) { inner ->
            LazyColumn(
                Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).background(BrandGreenSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Payments, null, tint = BrandGreen)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(deuda.nombreCompleto, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BrandNavy)
                            Text(
                                listOfNotNull(deuda.codigoComunero, "Deuda ${Dinero.formato(deuda.total)}").joinToString(" · "),
                                color = BrandMuted, fontSize = 12.sp
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        monto, vm::onMontoChanged, Modifier.fillMaxWidth(),
                        label = { Text("Monto recibido *") },
                        prefix = { Text("$ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = errores[CampoPago.MONTO] != null,
                        supportingText = { Text(errores[CampoPago.MONTO] ?: "Se reparte desde la multa más antigua; puede ajustarlo abajo") }
                    )
                }
                item {
                    Text("MULTAS CON SALDO · ${s.filas.size}", color = BrandMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
                item {
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrandLine),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column {
                            s.filas.forEachIndexed { i, fila ->
                                FilaMulta(fila, vm::onSeleccionChanged, vm::onImporteChanged)
                                if (i < s.filas.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val montoCentavos = Dinero.parsear(monto)?.let { runCatching { Dinero.aCentavos(it) }.getOrNull() }
                        Text(
                            "Aplicado ${Dinero.formato(s.aplicado)}" + (montoCentavos?.let { " de ${Dinero.formato(it)}" } ?: ""),
                            color = if (montoCentavos != null && montoCentavos != s.aplicado) MultaTextoRojo else BrandNavy,
                            fontWeight = FontWeight.Bold, fontSize = 14.sp
                        )
                        Text("Deuda después del pago: ${Dinero.formato(s.deudaResultante)}", color = BrandMuted, fontSize = 12.sp)
                        errores[CampoPago.APLICACIONES]?.let {
                            Text(
                                it,
                                Modifier.fillMaxWidth().background(MultaFondoRojo, RoundedCornerShape(10.dp)).padding(10.dp),
                                color = MultaTextoRojo, fontSize = 12.sp
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onTerminar, Modifier.weight(0.8f).height(50.dp), shape = RoundedCornerShape(11.dp)) {
                            Text("Cancelar", fontWeight = FontWeight.Bold)
                        }
                        Button(vm::revisar, Modifier.weight(1.4f).height(50.dp), enabled = !guardando, shape = RoundedCornerShape(11.dp)) {
                            Text("Registrar pago", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    val r = resumen
    if (r != null && deuda != null) {
        ConfirmarPagoDialog(deuda.nombreCompleto, r, guardando, vm::confirmar, vm::cerrarResumen)
    }
}

@Composable
private fun FilaMulta(
    fila: FilaCobro,
    onSeleccion: (String, Boolean) -> Unit,
    onImporte: (String, String) -> Unit
) {
    val m = fila.multa
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(fila.seleccionada, { onSeleccion(m.multaId, it) })
        Column(Modifier.weight(1f)) {
            Text(m.motivo, color = BrandNavy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                "${formatoDia(m.fechaEmision)} · saldo ${Dinero.formato(m.saldo)}" +
                    if (m.abonado > 0) " de ${Dinero.formato(m.importe)}" else "",
                color = BrandMuted, fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            fila.importe, { onImporte(m.multaId, it) }, Modifier.width(110.dp),
            enabled = fila.seleccionada,
            prefix = { Text("$") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun Mensaje(texto: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(texto, color = BrandMuted)
    }
}
