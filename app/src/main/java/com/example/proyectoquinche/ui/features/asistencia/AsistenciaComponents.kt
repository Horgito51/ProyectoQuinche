package com.example.proyectoquinche.ui.features.asistencia

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.ui.compose.BrandBlue
import com.example.proyectoquinche.ui.compose.BrandBlueSoft
import com.example.proyectoquinche.ui.compose.BrandGold
import com.example.proyectoquinche.ui.compose.BrandGoldSoft
import com.example.proyectoquinche.ui.compose.BrandGreen
import com.example.proyectoquinche.ui.compose.BrandGreenSoft
import com.example.proyectoquinche.ui.compose.BrandMuted
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.util.Locale

internal val PuntoVerde = Color(0xFF39A96D)
internal val PuntoRojo = Color(0xFFCE625B)
internal val TextoDorado = Color(0xFF987019)
internal val TextoRojo = Color(0xFFB74840)
internal val FondoRojo = Color(0xFFFBE9E8)

/** Color de fondo, de texto y del punto de cada estado de asistencia. */
internal data class ColoresEstado(val fondo: Color, val texto: Color, val punto: Color)

internal fun EstadoAsistencia.colores(): ColoresEstado = when (this) {
    EstadoAsistencia.ASISTE -> ColoresEstado(BrandGreenSoft, BrandGreen, PuntoVerde)
    EstadoAsistencia.ATRASO -> ColoresEstado(BrandGoldSoft, TextoDorado, BrandGold)
    EstadoAsistencia.FALTA -> ColoresEstado(FondoRojo, TextoRojo, PuntoRojo)
    EstadoAsistencia.JUSTIFICADO -> ColoresEstado(BrandBlueSoft, BrandBlue, BrandBlue)
}

internal fun TipoEvento?.etiqueta(): String = this?.etiqueta ?: "Otro"

private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

internal fun parseFecha(iso: String): LocalDateTime? = try {
    LocalDateTime.parse(iso)
} catch (e: DateTimeParseException) {
    null
}

/** "24 may 2026 · 18:00" */
internal fun formatoFechaHora(iso: String): String = parseFecha(iso)?.let {
    "${it.dayOfMonth} ${MESES[it.monthValue - 1]} ${it.year} · %02d:%02d".format(it.hour, it.minute)
} ?: iso

/** "24 may 2026" */
internal fun formatoFecha(iso: String): String = parseFecha(iso)?.let {
    "${it.dayOfMonth} ${MESES[it.monthValue - 1]} ${it.year}"
} ?: iso

private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")

/** "$ 10,00" */
internal fun formatoMonto(valor: Double): String = String.format(LOCALE_EC, "$ %,.2f", valor)

/** Bloque de calendario del prototipo (día y mes abreviado sobre fondo azul suave). */
@Composable
internal fun CalendarioBox(iso: String, modifier: Modifier = Modifier) {
    val fecha = parseFecha(iso)
    Column(
        modifier.size(45.dp, 48.dp).background(BrandBlueSoft, RoundedCornerShape(8.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(fecha?.dayOfMonth?.toString() ?: "–", color = BrandBlue, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp)
        Text(fecha?.let { MESES[it.monthValue - 1].uppercase() }.orEmpty(), color = BrandBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

/** Contadores con punto de color: "3 Asisten · 1 Atraso · 1 Falta · 0 Justif.". */
@Composable
internal fun ResumenAsistencia(
    asisten: Int,
    atrasos: Int,
    faltas: Int,
    justificados: Int,
    modifier: Modifier = Modifier,
    centrado: Boolean = false
) {
    Row(
        modifier,
        horizontalArrangement = if (centrado) Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Contador(asisten, if (asisten == 1) "Asiste" else "Asisten", EstadoAsistencia.ASISTE)
        Contador(atrasos, if (atrasos == 1) "Atraso" else "Atrasos", EstadoAsistencia.ATRASO)
        Contador(faltas, if (faltas == 1) "Falta" else "Faltas", EstadoAsistencia.FALTA)
        Contador(justificados, "Justif.", EstadoAsistencia.JUSTIFICADO)
    }
}

@Composable
private fun Contador(valor: Int, etiqueta: String, estado: EstadoAsistencia) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(estado.colores().punto, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text("$valor $etiqueta", color = BrandMuted, fontSize = 11.sp)
    }
}
