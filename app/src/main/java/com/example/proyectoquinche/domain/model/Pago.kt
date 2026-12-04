package com.example.proyectoquinche.domain.model

import com.example.proyectoquinche.domain.enums.SyncStatus

/** Valores de caja que usa el módulo de multas (acordados con el módulo de caja). */
object Caja {
    /** tipo_movimiento 4 = "Multa pagada" (INGRESO). Solo el módulo de multas crea movimientos de este tipo. */
    const val TIPO_MULTA_PAGADA = 4
}

/** Un pago (movimiento) visto desde una multa: cuánto de ese pago se aplicó a ella. Centavos. */
data class PagoAplicado(
    val movimientoId: String,
    /** ISO-8601 sin zona. */
    val fecha: String,
    val concepto: String,
    /** Parte del pago aplicada a esta multa. */
    val importeAplicado: Long,
    /** Monto total del movimiento (puede cubrir varias multas). */
    val montoTotal: Long,
    val registradoPorNombre: String?,
    val syncStatus: SyncStatus
) {
    val cubreVariasMultas: Boolean get() = montoTotal > importeAplicado
}
