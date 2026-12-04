package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.AplicacionPago
import com.example.proyectoquinche.domain.model.CampoPago
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaPorCobrar
import com.example.proyectoquinche.domain.model.PagoValidado
import java.math.BigDecimal

sealed interface ResultadoValidacionPago {
    data class Valido(val pago: PagoValidado) : ResultadoValidacionPago
    data class Invalido(val errores: Map<CampoPago, String>) : ResultadoValidacionPago
}

/**
 * Reparte y valida un pago entre las multas de un comunero. No depende de Android
 * ni de Room. Todo en centavos.
 *
 * - El reparto automático cubre primero la multa más antigua (fecha de emisión).
 * - El monto debe ser > 0, con máximo 2 decimales y sin superar la deuda.
 * - Cada importe aplicado debe ser > 0 y no superar el saldo de su multa.
 * - La suma de lo aplicado debe ser igual al monto recibido (como en los datos semilla).
 */
class DistribuirPagoUseCase {

    /** Reparte [monto] entre [multas], de la más antigua a la más reciente. multa_id → centavos (solo > 0). */
    fun distribuir(monto: Long, multas: List<MultaPorCobrar>): Map<String, Long> {
        var restante = monto.coerceAtLeast(0)
        val resultado = linkedMapOf<String, Long>()
        for (multa in ordenar(multas)) {
            if (restante <= 0) break
            val aplicado = minOf(restante, multa.saldo)
            if (aplicado > 0) {
                resultado[multa.multaId] = aplicado
                restante -= aplicado
            }
        }
        return resultado
    }

    /**
     * @param montoTexto monto recibido tal como lo escribió el usuario.
     * @param importes multa_id → importe escrito para cada multa seleccionada.
     * @param multas multas vigentes con saldo del comunero (estado actual).
     */
    fun validar(
        montoTexto: String,
        importes: Map<String, String>,
        multas: List<MultaPorCobrar>
    ): ResultadoValidacionPago {
        val errores = mutableMapOf<CampoPago, String>()
        val deuda = multas.sumOf { it.saldo }

        val monto = leerImporte(montoTexto)
        when {
            montoTexto.isBlank() -> errores[CampoPago.MONTO] = "Ingrese el monto recibido"
            monto == null -> errores[CampoPago.MONTO] = "El monto no es válido"
            monto.signum() <= 0 -> errores[CampoPago.MONTO] = "El monto debe ser mayor a 0"
            monto.stripTrailingZeros().scale() > 2 -> errores[CampoPago.MONTO] = "Use máximo 2 decimales"
            Dinero.aCentavos(monto) > deuda ->
                errores[CampoPago.MONTO] = "El monto supera la deuda del comunero (${Dinero.formato(deuda)})"
        }

        val porId = multas.associateBy { it.multaId }
        val aplicaciones = mutableListOf<AplicacionPago>()
        for ((multaId, texto) in importes) {
            if (texto.isBlank()) continue
            val multa = porId[multaId]
            if (multa == null) {
                errores[CampoPago.APLICACIONES] = "Una de las multas seleccionadas ya no tiene saldo pendiente"
                continue
            }
            val valor = leerImporte(texto)
            val etiqueta = "la multa del ${formatoFecha(multa.fechaEmision)}"
            when {
                valor == null -> errores[CampoPago.APLICACIONES] = "El importe de $etiqueta no es válido"
                valor.stripTrailingZeros().scale() > 2 -> errores[CampoPago.APLICACIONES] = "Use máximo 2 decimales en $etiqueta"
                valor.signum() == 0 -> Unit
                Dinero.aCentavos(valor) > multa.saldo ->
                    errores[CampoPago.APLICACIONES] = "El importe de $etiqueta supera su saldo (${Dinero.formato(multa.saldo)})"
                else -> {
                    val centavos = Dinero.aCentavos(valor)
                    aplicaciones += AplicacionPago(multaId, centavos, cubreSaldo = centavos == multa.saldo)
                }
            }
        }

        if (CampoPago.APLICACIONES !in errores) {
            val aplicado = aplicaciones.sumOf { it.importe }
            when {
                aplicaciones.isEmpty() -> errores[CampoPago.APLICACIONES] = "Seleccione al menos una multa con un importe"
                CampoPago.MONTO !in errores && monto != null && aplicado != Dinero.aCentavos(monto) ->
                    errores[CampoPago.APLICACIONES] =
                        "Lo aplicado (${Dinero.formato(aplicado)}) no coincide con el monto recibido (${Dinero.formato(Dinero.aCentavos(monto))})"
            }
        }

        if (errores.isNotEmpty()) return ResultadoValidacionPago.Invalido(errores)
        val orden = ordenar(multas).map { it.multaId }
        return ResultadoValidacionPago.Valido(
            PagoValidado(
                monto = Dinero.aCentavos(requireNotNull(monto)),
                aplicaciones = aplicaciones.sortedBy { orden.indexOf(it.multaId) }
            )
        )
    }

    private fun ordenar(multas: List<MultaPorCobrar>): List<MultaPorCobrar> =
        multas.sortedWith(compareBy<MultaPorCobrar> { it.fechaEmision }.thenBy { it.multaId })

    /** Acepta "0" (multa marcada sin importe) además de lo que acepta [Dinero.parsear]. */
    private fun leerImporte(texto: String): BigDecimal? = Dinero.parsear(texto)

    private fun formatoFecha(iso: String): String =
        iso.take(10).split("-").takeIf { it.size == 3 }?.let { (a, m, d) -> "$d/$m/$a" } ?: iso
}
