package com.example.proyectoquinche.ui.features.multas

/** Rutas de navegación del módulo de multas y pagos. */
object MultasRutas {
    const val LISTA = "multas"
    const val NUEVA = "multas/nueva"
    const val DETALLE = "multas/{multaId}/detalle"
    const val DEUDORES = "multas/deudores"
    const val REVISAR = "multas/revisar"
    /** Multas de un solo comunero (desde Deudores). */
    const val DEL_COMUNERO = "multas/comunero/{comuneroId}"

    /** Registro de un pago del comunero; [multaId] preselecciona una multa. */
    const val PAGO = "multas/pago/{comuneroId}?multaId={multaId}"

    /** Historial de pagos; con [comuneroId], solo los de ese comunero. */
    const val HISTORIAL = "multas/historial?comuneroId={comuneroId}"
    const val PAGO_DETALLE = "multas/pagos/{movimientoId}"

    fun historial(comuneroId: String? = null): String =
        if (comuneroId == null) "multas/historial" else "multas/historial?comuneroId=$comuneroId"

    fun pagoDetalle(movimientoId: String): String = "multas/pagos/$movimientoId"

    fun detalle(multaId: String): String = "multas/$multaId/detalle"

    fun pago(comuneroId: String, multaId: String? = null): String =
        if (multaId == null) "multas/pago/$comuneroId" else "multas/pago/$comuneroId?multaId=$multaId"

    fun delComunero(comuneroId: String): String = "multas/comunero/$comuneroId"
}
