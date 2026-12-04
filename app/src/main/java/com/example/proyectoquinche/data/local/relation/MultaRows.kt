package com.example.proyectoquinche.data.local.relation

import com.example.proyectoquinche.domain.enums.SyncStatus

/**
 * Multa con su comunero, su regla y lo abonado (suma de pago_multa_detalle, en
 * centavos). El importe de la multa llega como Double; el repositorio lo pasa a centavos.
 */
data class MultaRow(
    val multaId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val motivo: String,
    val importe: Double,
    /** Suma de pago_multa_detalle.importe_centavos. */
    val abonadoCentavos: Long,
    /** "yyyy-MM-dd" */
    val fechaEmision: String,
    val asistenciaId: String?,
    val syncStatus: SyncStatus
)

/** [MultaRow] más la regla y el evento que la originó (si es automática). */
data class MultaDetalleRow(
    val multaId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val reglaId: String,
    val motivo: String,
    val valorReferencial: Double,
    val importe: Double,
    /** Suma de pago_multa_detalle.importe_centavos. */
    val abonadoCentavos: Long,
    val fechaEmision: String,
    val asistenciaId: String?,
    val estadoAsistencia: String?,
    val eventoFecha: String?,
    val eventoTipo: String?,
    val eventoDescripcion: String?,
    val syncStatus: SyncStatus
)

/** Anulación de una multa automática con el comunero y el evento de su asistencia. */
data class AnulacionAsistenciaRow(
    val anulacionId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val eventoFecha: String?,
    val eventoTipo: String?
)

/** Un pago aplicado a una multa, con el nombre de quien lo registró. */
data class PagoAplicadoRow(
    val movimientoId: String,
    val fecha: String,
    val concepto: String,
    val importeCentavos: Long,
    val montoCentavos: Long,
    val registradoPorNombre: String?,
    val syncStatus: SyncStatus
)

/** Fila del historial de pagos. */
data class PagoResumenRow(
    val movimientoId: String,
    val fecha: String,
    val concepto: String,
    val montoCentavos: Long,
    val comuneroId: String?,
    val nombres: String?,
    val apellidos: String?,
    val codigoComunero: String?,
    val registradoPorNombre: String?,
    val multasCubiertas: Int,
    val syncStatus: SyncStatus
)

/** Multa cubierta por un pago. */
data class LineaPagoRow(
    val multaId: String,
    val importeCentavos: Long,
    val motivo: String?,
    val fechaEmision: String?
)
