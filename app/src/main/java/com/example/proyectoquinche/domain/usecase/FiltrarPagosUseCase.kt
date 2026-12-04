package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.PagoResumen
import com.example.proyectoquinche.util.TextNormalizer

/** Filtros del historial de pagos. Fechas "yyyy-MM-dd", inclusivas; null = sin límite. */
data class FiltroPagos(
    val desde: String? = null,
    val hasta: String? = null,
    val texto: String = "",
    val soloPendientes: Boolean = false,
    /** Solo los pagos de un comunero. */
    val comuneroId: String? = null
)

data class ResultadoFiltroPagos(
    val pagos: List<PagoResumen>,
    /** Suma de los pagos filtrados, en centavos. */
    val total: Long
) {
    val cantidad: Int get() = pagos.size
}

/** Filtra el historial de pagos y suma lo cobrado. No depende de Android ni de Room. */
class FiltrarPagosUseCase {

    operator fun invoke(pagos: List<PagoResumen>, filtro: FiltroPagos): ResultadoFiltroPagos {
        val visibles = pagos.filter { pago ->
            val dia = pago.fecha.take(10)
            (filtro.comuneroId == null || pago.comuneroId == filtro.comuneroId) &&
                (filtro.desde == null || dia >= filtro.desde) &&
                (filtro.hasta == null || dia <= filtro.hasta) &&
                (!filtro.soloPendientes || pago.pendiente) &&
                TextNormalizer.matches(filtro.texto, pago.nombreCompleto, pago.codigoComunero, pago.concepto)
        }
        return ResultadoFiltroPagos(visibles, visibles.sumOf { it.monto })
    }
}
