package com.example.proyectoquinche.domain.usecase

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** Una multa dentro de un pago: su fecha de emisión y si el pago cubre todo su saldo. */
data class MultaEnPago(
    /** "yyyy-MM-dd" */
    val fechaEmision: String,
    val cubreSaldo: Boolean
)

/**
 * Arma movimiento.concepto con las mismas convenciones de los datos semilla:
 * - una multa, pagada por completo: "Pago de multa del 07/11/2026"
 * - una multa, abono parcial: "Abono a multa del 25/10/2026"
 * - varias multas: "Pago de 2 multas pendientes"
 */
class ConceptoPagoUseCase {

    operator fun invoke(multas: List<MultaEnPago>): String {
        require(multas.isNotEmpty()) { "Un pago debe aplicarse al menos a una multa" }
        if (multas.size > 1) return "Pago de ${multas.size} multas pendientes"
        val multa = multas.single()
        val fecha = formatear(multa.fechaEmision)
        return if (multa.cubreSaldo) "Pago de multa del $fecha" else "Abono a multa del $fecha"
    }

    private fun formatear(iso: String): String = try {
        LocalDate.parse(iso.take(10)).format(FORMATO)
    } catch (e: DateTimeParseException) {
        iso
    }

    private companion object {
        val FORMATO: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}
