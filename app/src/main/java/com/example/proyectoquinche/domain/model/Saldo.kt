package com.example.proyectoquinche.domain.model

import com.example.proyectoquinche.domain.enums.SyncStatus

/** Anulación (cancelación) de una multa: tabla anulacion_multa. */
data class Cancelacion(
    val anulacionId: String,
    val motivo: String,
    /** ISO-8601 sin zona ("yyyy-MM-ddTHH:mm:ss"). */
    val fecha: String,
    val registradoPor: String,
    /** Nombre de quien la registró, si se conoce en el dispositivo. */
    val registradoPorNombre: String? = null,
    val syncStatus: SyncStatus = SyncStatus.SYNCED
)

/** Deuda de un comunero: suma de los saldos de sus multas vigentes. Centavos. */
data class DeudaComunero(
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val deuda: Long,
    /** Multas con saldo pendiente (pendientes o parciales). */
    val multasConSaldo: Int
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
}

/** Resumen de deuda de toda la comunidad. Centavos. */
data class ResumenDeuda(
    val total: Long,
    /** Comuneros con deuda mayor a 0, de mayor a menor deuda. */
    val deudores: List<DeudaComunero>,
    /** Multas cuyo abonado supera el importe (dato inconsistente que hay que revisar). */
    val multasConExcedente: Int
) {
    val comunerosConDeuda: Int get() = deudores.size

    companion object {
        val VACIO = ResumenDeuda(0, emptyList(), 0)
    }
}

/**
 * Anulación de una multa por atraso reiterado que ya no cancela ninguna multa
 * (el módulo de eventos la regeneró ligada a otra asistencia) y multas del mismo
 * comunero a las que se puede volver a aplicar.
 */
data class RevisionCancelacion(
    val anulacionId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val motivo: String,
    val fecha: String,
    /** Evento de la asistencia original, si sigue en el dispositivo. */
    val eventoFecha: String?,
    val eventoTipo: String?,
    val candidatas: List<MultaResumen>
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
}
