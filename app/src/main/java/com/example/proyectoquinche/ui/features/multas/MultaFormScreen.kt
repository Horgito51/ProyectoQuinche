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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy
import com.example.proyectoquinche.util.TextNormalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Registro de una multa manual. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultaFormScreen(
    onTerminar: () -> Unit,
    vm: MultaFormViewModel = viewModel(factory = MultaFormViewModel.Factory)
) {
    val comuneroId by vm.comuneroId.collectAsStateWithLifecycle()
    val reglaId by vm.reglaId.collectAsStateWithLifecycle()
    val fecha by vm.fecha.collectAsStateWithLifecycle()
    val importe by vm.importe.collectAsStateWithLifecycle()
    val comuneros by vm.comuneros.collectAsStateWithLifecycle()
    val reglas by vm.reglasVigentes.collectAsStateWithLifecycle()
    val errores by vm.errores.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    val puedeEditar by vm.puedeEditar.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var abrirFecha by remember { mutableStateOf(false) }
    var abrirComunero by remember { mutableStateOf(false) }
    var abrirRegla by remember { mutableStateOf(false) }
    var busquedaComunero by rememberSaveable { mutableStateOf("") }

    val seleccionado = comuneros.firstOrNull { it.comuneroId == comuneroId }
    val regla = reglas.firstOrNull { it.reglaId == reglaId }

    LaunchedEffect(Unit) {
        vm.events.collect {
            when (it) {
                MultaFormEvent.Guardada -> onTerminar()
                is MultaFormEvent.Fallo -> snackbar.showSnackbar("No se pudo guardar: ${it.mensaje}")
            }
        }
    }
    LaunchedEffect(errores) { if (errores.isNotEmpty()) snackbar.showSnackbar("Revise los campos marcados") }
    LaunchedEffect(seleccionado?.comuneroId) {
        seleccionado?.let { busquedaComunero = it.nombreCompleto }
    }

    if (!puedeEditar) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Su rol no permite registrar multas.", color = BrandMuted)
        }
        return
    }

    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).background(MultaFondoRojo, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = MultaTextoRojo)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Nueva multa", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                        Text("Multa manual registrada por la tesorería", color = BrandMuted, fontSize = 13.sp)
                    }
                }
            }
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandLine),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Comunero: buscador con sugerencias
                        val sugerencias = comuneros
                            .filter { TextNormalizer.matches(busquedaComunero, it.nombreCompleto, it.codigoComunero) || busquedaComunero == seleccionado?.nombreCompleto }
                            .take(MAX_SUGERENCIAS)
                        ExposedDropdownMenuBox(abrirComunero, { abrirComunero = it }) {
                            OutlinedTextField(
                                busquedaComunero,
                                { busquedaComunero = it; abrirComunero = true },
                                Modifier.menuAnchor(MenuAnchorType.PrimaryEditable).fillMaxWidth(),
                                label = { Text("Comunero *") },
                                placeholder = { Text("Buscar por nombre o código") },
                                singleLine = true,
                                isError = errores[CampoMulta.COMUNERO] != null,
                                supportingText = (errores[CampoMulta.COMUNERO] ?: seleccionado?.codigoComunero)?.let { { Text(it) } },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abrirComunero) }
                            )
                            if (sugerencias.isNotEmpty()) {
                                ExposedDropdownMenu(abrirComunero, { abrirComunero = false }) {
                                    sugerencias.forEach { c ->
                                        DropdownMenuItem(
                                            { Text(listOfNotNull(c.nombreCompleto, c.codigoComunero).joinToString(" · ")) },
                                            {
                                                vm.onComuneroSelected(c.comuneroId)
                                                busquedaComunero = c.nombreCompleto
                                                abrirComunero = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        SelectorCampo(
                            "Fecha de emisión *", formatoDia(fecha), Icons.Default.CalendarMonth,
                            errores[CampoMulta.FECHA], Modifier.fillMaxWidth()
                        ) { abrirFecha = true }

                        // Motivo: solo reglas manuales vigentes en la fecha
                        ExposedDropdownMenuBox(abrirRegla, { abrirRegla = it }) {
                            OutlinedTextField(
                                regla?.motivo.orEmpty(), {},
                                Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                readOnly = true,
                                label = { Text("Motivo *") },
                                isError = errores[CampoMulta.REGLA] != null,
                                supportingText = (errores[CampoMulta.REGLA]
                                    ?: if (reglas.isEmpty()) "No hay motivos manuales vigentes en esta fecha" else null
                                    )?.let { { Text(it) } },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abrirRegla) }
                            )
                            ExposedDropdownMenu(abrirRegla, { abrirRegla = false }) {
                                reglas.forEach { r ->
                                    DropdownMenuItem(
                                        { Text("${r.motivo} · ${Dinero.formato(r.valorReferencial)}") },
                                        { vm.onReglaSelected(r); abrirRegla = false }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            importe, vm::onImporteChanged, Modifier.fillMaxWidth(),
                            label = { Text("Importe *") },
                            prefix = { Text("$ ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = errores[CampoMulta.IMPORTE] != null,
                            supportingText = (errores[CampoMulta.IMPORTE]
                                ?: regla?.let { "Valor de la regla: ${Dinero.formato(it.valorReferencial)}" }
                                )?.let { { Text(it) } }
                        )
                    }
                }
            }
            item {
                Text(
                    "La multa se guarda en este dispositivo y se envía al servidor cuando haya conexión. Una vez registrada no se puede editar.",
                    color = BrandMuted, fontSize = 11.sp
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onTerminar, Modifier.weight(0.8f).height(50.dp), shape = RoundedCornerShape(11.dp)) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }
                    Button(vm::guardar, Modifier.weight(1.4f).height(50.dp), enabled = !guardando, shape = RoundedCornerShape(11.dp)) {
                        if (guardando) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Guardar multa", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (abrirFecha) {
        val inicial = runCatching { LocalDate.parse(fecha) }.getOrNull() ?: LocalDate.now()
        val finDeHoy = LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = inicial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis < finDeHoy
            }
        )
        DatePickerDialog(
            onDismissRequest = { abrirFecha = false },
            confirmButton = {
                TextButton({
                    estado.selectedDateMillis?.let { vm.onFechaSelected(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    abrirFecha = false
                }) { Text("Aceptar") }
            },
            dismissButton = { TextButton({ abrirFecha = false }) { Text("Cancelar") } }
        ) { DatePicker(estado) }
    }
}

private const val MAX_SUGERENCIAS = 8

@Composable
private fun SelectorCampo(
    label: String,
    valor: String,
    icono: ImageVector,
    error: String?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(modifier) {
        OutlinedTextField(
            valor, {}, Modifier.fillMaxWidth(),
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(icono, null, tint = BrandMuted) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true
        )
        Box(Modifier.matchParentSize().padding(top = 8.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick))
    }
}
