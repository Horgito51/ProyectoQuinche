package com.example.proyectoquinche.ui.features.asistencia

/** Rutas de navegación del módulo de eventos y asistencias. */
object EventosRutas {
    const val LISTA = "eventos"
    const val FORM = "eventos/form?eventoId={eventoId}"
    const val ASISTENCIA = "eventos/{eventoId}/asistencia"

    fun form(eventoId: String? = null): String =
        if (eventoId == null) "eventos/form" else "eventos/form?eventoId=$eventoId"

    fun asistencia(eventoId: String): String = "eventos/$eventoId/asistencia"
}
