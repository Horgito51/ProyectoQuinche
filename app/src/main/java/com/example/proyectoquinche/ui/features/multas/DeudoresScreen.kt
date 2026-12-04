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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.proyectoquinche.domain.model.DeudaComunero
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.ui.compose.BrandLine
import com.example.proyectoquinche.ui.compose.BrandMuted
import com.example.proyectoquinche.ui.compose.BrandNavy

/** Comuneros con deuda pendiente, de mayor a menor. */
@Composable
fun DeudoresScreen(
    onAbrir: (String) -> Unit,
    vm: DeudoresViewModel = viewModel(factory = DeudoresViewModel.Factory)
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val q by vm.busqueda.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Deudores", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandNavy)
                Text(
                    "${Dinero.formato(s.resumen.total)} pendientes · " +
                        if (s.resumen.comunerosConDeuda == 1) "1 comunero" else "${s.resumen.comunerosConDeuda} comuneros",
                    color = BrandMuted, fontSize = 12.sp
                )
            }
        }
        if (s.resumen.multasConExcedente > 0) {
            item {
                Text(
                    "Hay ${s.resumen.multasConExcedente} multa(s) con abonos mayores a su valor. Revíselas en el listado.",
                    Modifier.fillMaxWidth().background(MultaFondoRojo, RoundedCornerShape(10.dp)).padding(10.dp),
                    color = MultaTextoRojo, fontSize = 12.sp
                )
            }
        }
        item {
            OutlinedTextField(
                q, vm::onBusquedaChanged, Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar por nombre o código") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = BrandMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
            )
        }
        when {
            s.cargando -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            s.visibles.isEmpty() -> item {
                Text(
                    if (s.resumen.deudores.isEmpty()) "Ningún comunero tiene deudas pendientes." else "No hay deudores que coincidan.",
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
                        s.visibles.forEachIndexed { index, deudor ->
                            DeudorFila(deudor) { onAbrir(deudor.comuneroId) }
                            if (index < s.visibles.lastIndex) HorizontalDivider(color = Color(0xFFEDF0EF))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeudorFila(deudor: DeudaComunero, onAbrir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).background(MultaFondoRojo, CircleShape), contentAlignment = Alignment.Center) {
            Text(deudor.nombres.take(1) + deudor.apellidos.take(1), color = MultaTextoRojo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(deudor.nombreCompleto, fontWeight = FontWeight.Bold, color = BrandNavy, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    deudor.codigoComunero,
                    if (deudor.multasConSaldo == 1) "1 multa con saldo" else "${deudor.multasConSaldo} multas con saldo"
                ).joinToString(" · "),
                color = BrandMuted, fontSize = 11.sp
            )
        }
        Text(Dinero.formato(deudor.deuda), fontWeight = FontWeight.Bold, color = MultaTextoRojo, fontSize = 14.sp)
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFF9DA8A2), modifier = Modifier.size(18.dp))
    }
}
