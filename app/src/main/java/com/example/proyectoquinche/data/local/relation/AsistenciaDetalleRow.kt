package com.example.proyectoquinche.data.local.relation

/** Asistencia con los datos del comunero; las multas se consultan aparte. */
data class AsistenciaDetalleRow(
    val asistenciaId: String,
    val eventoId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val estado: String
)
