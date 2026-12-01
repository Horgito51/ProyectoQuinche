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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.CampoEvento
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Registro y edición de un evento (solo la secretaria). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventoFormScreen(
    onTerminar: () -> Unit,
    vm: EventoFormViewModel = viewModel(factory = EventoFormViewModel.Factory)
) {
    val fecha by vm.fecha.collectAsStateWithLifecycle()
    val hora by vm.hora.collectAsStateWithLifecycle()
    val tipo by vm.tipo.collectAsStateWithLifecycle()
    val descripcion by vm.descripcion.collectAsStateWithLifecycle()
    val errores by vm.errores.collectAsStateWithLifecycle()
    val guardando by vm.guardando.collectAsStateWithLifecycle()
    val aviso by vm.avisoMultas.collectAsStateWithLifecycle()
    val puedeEditar by vm.puedeEditar.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var abrirFecha by remember { mutableStateOf(false) }
    var abrirHora by remember { mutableStateOf(false) }
    var abrirTipo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.events.collect {
            when (it) {
                EventoFormEvent.Guardado -> onTerminar()
                is EventoFormEvent.Fallo -> snackbar.showSnackbar("No se pudo guardar: ${it.mensaje}")
            }
        }
    }
    LaunchedEffect(errores) { if (errores.isNotEmpty()) snackbar.showSnackbar("Revise los campos marcados") }

    if (!puedeEditar) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Solo la secretaria puede registrar o editar eventos.", color = BrandMuted)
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
                    Box(Modifier.size(48.dp).background(BrandGreenSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.CalendarMonth, null, tint = BrandGreen)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Datos del evento", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                        Text("Complete la información del evento", color = BrandMuted, fontSize = 13.sp)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SelectorCampo(
                                "Fecha *", fecha.takeIf { it.isNotEmpty() }?.let { formatoFecha("${it}T00:00:00") }.orEmpty(),
                                Icons.Default.CalendarMonth, errores[CampoEvento.FECHA], Modifier.weight(1.3f)
                            ) { abrirFecha = true }
                            SelectorCampo("Hora *", hora, Icons.Default.Schedule, null, Modifier.weight(1f)) { abrirHora = true }
                        }
                        ExposedDropdownMenuBox(abrirTipo, { abrirTipo = it }) {
                            OutlinedTextField(
                                tipo?.etiqueta.orEmpty(), {},
                                Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                readOnly = true,
                                label = { Text("Tipo de evento *") },
                                isError = errores[CampoEvento.TIPO] != null,
                                supportingText = errores[CampoEvento.TIPO]?.let { { Text(it) } },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abrirTipo) }
                            )
                            ExposedDropdownMenu(abrirTipo, { abrirTipo = false }) {
                                TipoEvento.entries.forEach { t ->
                                    DropdownMenuItem({ Text(t.etiqueta) }, { vm.onTipoSelected(t); abrirTipo = false })
                                }
                            }
                        }
                        OutlinedTextField(
                            descripcion, vm::onDescripcionChanged, Modifier.fillMaxWidth(),
                            label = { Text("Descripción") },
                            placeholder = { Text("Ej. Asamblea general ordinaria") },
                            minLines = 2,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                        )
                    }
                }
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
                            Text("Guardar evento", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (abrirFecha) {
        val inicial = runCatching { LocalDate.parse(fecha) }.getOrNull() ?: LocalDate.now()
        val estado = rememberDatePickerState(initialSelectedDateMillis = inicial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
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

    if (abrirHora) {
        val partes = hora.split(":")
        val estado = rememberTimePickerState(
            initialHour = partes.getOrNull(0)?.toIntOrNull() ?: 18,
            initialMinute = partes.getOrNull(1)?.toIntOrNull() ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { abrirHora = false },
            confirmButton = { TextButton({ vm.onHoraSelected(estado.hour, estado.minute); abrirHora = false }) { Text("Aceptar") } },
            dismissButton = { TextButton({ abrirHora = false }) { Text("Cancelar") } },
            title = { Text("Hora del evento") },
            text = { TimePicker(estado) }
        )
    }

    aviso?.let { afectadas ->
        AlertDialog(
            onDismissRequest = vm::descartarAviso,
            icon = { Icon(Icons.Default.WarningAmber, null, tint = TextoDorado) },
            title = { Text("Se recalcularán las multas") },
            text = {
                Text(
                    buildString {
                        append("Al cambiar el tipo o la fecha del evento, ")
                        append(
                            if (afectadas.sinAbonos == 1) "1 multa automática sin abonos se eliminará"
                            else "${afectadas.sinAbonos} multas automáticas sin abonos se eliminarán"
                        )
                        append(" y se volverán a generar con la regla vigente.")
                        if (afectadas.conAbonos > 0) {
                            append(
                                if (afectadas.conAbonos == 1) " La multa que ya tiene abonos no se modificará."
                                else " Las ${afectadas.conAbonos} multas que ya tienen abonos no se modificarán."
                            )
                        }
                    }
                )
            },
            confirmButton = { Button(vm::guardarConfirmado) { Text("Guardar cambios") } },
            dismissButton = { TextButton(vm::descartarAviso) { Text("Cancelar") } }
        )
    }
}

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
