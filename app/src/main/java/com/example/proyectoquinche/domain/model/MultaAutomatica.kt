package com.example.proyectoquinche.domain.model

/** Asistencia con la fecha y el tipo de su evento, para calcular multas automáticas. */
data class AsistenciaParaMulta(
    val asistenciaId: String,
    val comuneroId: String,
    val eventoId: String,
    /** ISO-8601 sin zona ("yyyy-MM-ddTHH:mm:ss"). */
    val eventoFecha: String,
    val eventoTipo: String,
    val estado: String
)

/** Multa existente de un comunero e indicador de si ya recibió abonos. */
data class MultaParaRevisar(
    val multaId: String,
    val comuneroId: String,
    val reglaId: String,
    val asistenciaId: String?,
    /** ISO-8601 ("yyyy-MM-dd"). */
    val fechaEmision: String,
    val tieneAbonos: Boolean
)

/** Regla de multa con su periodo de vigencia (fechas ISO "yyyy-MM-dd"). */
data class ReglaParaMulta(
    val reglaId: String,
    val motivo: String,
    val valorReferencial: Double,
    val vigenteDesde: String,
    val vigenteHasta: String?
)

/** Multa nueva que se debe insertar. */
data class MultaGenerada(
    val multaId: String,
    val comuneroId: String,
    val reglaId: String,
    val asistenciaId: String,
    val importeAplicado: Double,
    val fechaEmision: String
)

/** Cambios de multas que resultan de guardar la asistencia o editar un evento. */
data class PlanMultas(
    val crear: List<MultaGenerada>,
    /** multa_id de multas automáticas sin abonos que ya no corresponden. */
    val borrar: List<String>,
    /** multa_id de multas que ya no corresponden pero se conservan porque tienen abonos. */
    val conservadasConAbonos: List<String>,
    /** Motivos que debían generar multa pero no tienen regla vigente en la fecha del evento. */
    val motivosSinRegla: Set<String>
)

/** Multas automáticas de un evento que se verían afectadas al cambiar su tipo o fecha. */
data class MultasAfectadas(val sinAbonos: Int, val conAbonos: Int) {
    val total: Int get() = sinAbonos + conAbonos
}
