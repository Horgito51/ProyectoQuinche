package com.example.proyectoquinche.ui.features.multas

/** Rutas de navegación del módulo de multas y pagos. */
object MultasRutas {
    const val LISTA = "multas"
    const val NUEVA = "multas/nueva"
    const val DETALLE = "multas/{multaId}/detalle"

    fun detalle(multaId: String): String = "multas/$multaId/detalle"
}
