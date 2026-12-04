package com.example.proyectoquinche.data.local.relation

import com.example.proyectoquinche.domain.enums.SyncStatus

/**
 * Multa con su comunero, su regla y lo abonado (suma de aplicacion_pago_multa).
 * Los importes llegan como Double desde Room; el repositorio los pasa a centavos.
 */
data class MultaRow(
    val multaId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val motivo: String,
    val importe: Double,
    val abonado: Double,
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
    val abonado: Double,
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
