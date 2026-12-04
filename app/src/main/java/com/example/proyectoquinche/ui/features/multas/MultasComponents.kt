package com.example.proyectoquinche.ui.features.multas

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectoquinche.domain.model.EstadoPagoMulta
import com.example.proyectoquinche.ui.compose.BrandGoldSoft
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

internal val MultaTextoDorado = Color(0xFF987019)
internal val MultaTextoRojo = Color(0xFFB74840)
internal val MultaFondoRojo = Color(0xFFFBE9E8)
internal val MultaTextoGris = Color(0xFF5E6B73)
internal val MultaFondoGris = Color(0xFFEEF1F2)

internal data class ColoresPago(val fondo: Color, val texto: Color)

internal fun EstadoPagoMulta.colores(): ColoresPago = when (this) {
    EstadoPagoMulta.PENDIENTE -> ColoresPago(MultaFondoRojo, MultaTextoRojo)
    EstadoPagoMulta.PARCIAL -> ColoresPago(BrandGoldSoft, MultaTextoDorado)
    EstadoPagoMulta.PAGADA -> ColoresPago(BrandGreenSoft, BrandGreen)
    EstadoPagoMulta.CANCELADA -> ColoresPago(MultaFondoGris, MultaTextoGris)
}

/** Pastilla de color con texto en negrita. */
@Composable
internal fun EtiquetaMulta(texto: String, fondo: Color, color: Color, modifier: Modifier = Modifier) {
    Text(
        texto,
        modifier.background(fondo, RoundedCornerShape(15.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold
    )
}

@Composable
internal fun EtiquetaEstadoPago(estado: EstadoPagoMulta, modifier: Modifier = Modifier) {
    val c = estado.colores()
    EtiquetaMulta(estado.etiqueta, c.fondo, c.texto, modifier)
}

@Composable
internal fun EtiquetaPorSincronizar(modifier: Modifier = Modifier) {
    EtiquetaMulta("Por sincronizar", BrandGoldSoft, MultaTextoDorado, modifier)
}

private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

/** "2026-11-07" → "7 nov 2026" (acepta también fecha y hora ISO). */
internal fun formatoDia(iso: String): String = try {
    val fecha = LocalDate.parse(iso.take(10))
    "${fecha.dayOfMonth} ${MESES[fecha.monthValue - 1]} ${fecha.year}"
} catch (e: DateTimeParseException) {
    iso
}

/** "2026-11-07T18:00:00" → "7 nov 2026 · 18:00". */
internal fun formatoDiaHora(iso: String): String = try {
    val f = LocalDateTime.parse(iso.replace(' ', 'T'))
    "${f.dayOfMonth} ${MESES[f.monthValue - 1]} ${f.year} · %02d:%02d".format(f.hour, f.minute)
} catch (e: DateTimeParseException) {
    formatoDia(iso)
}
