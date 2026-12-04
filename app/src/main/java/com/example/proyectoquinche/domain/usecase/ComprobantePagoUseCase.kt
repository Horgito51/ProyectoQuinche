package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.PagoDetalle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Texto del comprobante de un pago de multas, para compartirlo (WhatsApp, correo…).
 * No depende de Android.
 */
class ComprobantePagoUseCase {

    operator fun invoke(detalle: PagoDetalle): String {
        val p = detalle.pago
        return buildString {
            appendLine("COMUNA SAN JOSÉ DEL QUINCHE")
            appendLine("Comprobante de pago de multas")
            appendLine("N.º ${numero(p.movimientoId)}")
            appendLine()
            appendLine("Fecha: ${fechaHora(p.fecha)}")
            appendLine("Comunero: ${p.nombreCompleto}${p.codigoComunero?.let { " ($it)" }.orEmpty()}")
            appendLine("Concepto: ${p.concepto}")
            appendLine()
            appendLine("Multas:")
            detalle.lineas.forEach { l ->
                val multa = listOfNotNull(l.motivo ?: "Multa", l.fechaEmision?.let { "del ${fecha(it)}" }).joinToString(" ")
                appendLine("• $multa: ${Dinero.formato(l.importeAplicado)}")
            }
            appendLine()
            appendLine("TOTAL PAGADO: ${Dinero.formato(p.monto)}")
            p.registradoPorNombre?.let { appendLine("Recibido por: $it") }
            if (p.pendiente) appendLine("(Registrado en el dispositivo; pendiente de envío al servidor)")
        }.trimEnd()
    }

    /** Primeros 8 caracteres del movimiento_id, en mayúsculas. */
    fun numero(movimientoId: String): String = movimientoId.replace("-", "").take(8).uppercase()

    private fun fechaHora(iso: String): String = try {
        LocalDateTime.parse(iso.replace(' ', 'T').take(19)).format(FECHA_HORA)
    } catch (e: DateTimeParseException) {
        iso
    }

    private fun fecha(iso: String): String = try {
        LocalDate.parse(iso.take(10)).format(FECHA)
    } catch (e: DateTimeParseException) {
        iso
    }

    private companion object {
        val FECHA_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}
