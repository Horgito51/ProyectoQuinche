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

/** Multa vigente con saldo que se puede incluir en un pago. Centavos. */
data class MultaPorCobrar(
    val multaId: String,
    val motivo: String,
    /** "yyyy-MM-dd" */
    val fechaEmision: String,
    val importe: Long,
    val abonado: Long
) {
    val saldo: Long get() = (importe - abonado).coerceAtLeast(0)
}

/** Deuda de un comunero lista para cobrar: sus multas con saldo, de la más antigua a la más reciente. */
data class DeudaParaPago(
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val multas: List<MultaPorCobrar>
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
    val total: Long get() = multas.sumOf { it.saldo }
}

/** Parte de un pago aplicada a una multa. Centavos. */
data class AplicacionPago(
    val multaId: String,
    val importe: Long,
    /** true si con este importe la multa queda pagada. */
    val cubreSaldo: Boolean
)

/** Pago ya validado, listo para guardarse. */
data class PagoValidado(
    val monto: Long,
    /** De la multa más antigua a la más reciente. */
    val aplicaciones: List<AplicacionPago>
)

enum class CampoPago { MONTO, APLICACIONES }

/** Fila del historial de pagos. Centavos. */
data class PagoResumen(
    val movimientoId: String,
    /** ISO-8601 sin zona. */
    val fecha: String,
    val concepto: String,
    val monto: Long,
    val comuneroId: String?,
    val nombres: String?,
    val apellidos: String?,
    val codigoComunero: String?,
    val registradoPorNombre: String?,
    val multasCubiertas: Int,
    val syncStatus: SyncStatus
) {
    val nombreCompleto: String get() = listOfNotNull(nombres, apellidos).joinToString(" ").trim().ifEmpty { "Comunero no disponible" }
    val pendiente: Boolean get() = syncStatus != SyncStatus.SYNCED
}

/** Una multa cubierta por un pago, con su estado actual. Centavos. */
data class LineaPago(
    val multaId: String,
    /** null si la multa ya no está en el dispositivo. */
    val motivo: String?,
    val fechaEmision: String?,
    val importeAplicado: Long,
    val estadoActual: EstadoPagoMulta?
) {
    val multaDisponible: Boolean get() = motivo != null
}

/** Pago con las multas que cubrió. */
data class PagoDetalle(
    val pago: PagoResumen,
    val lineas: List<LineaPago>
)
