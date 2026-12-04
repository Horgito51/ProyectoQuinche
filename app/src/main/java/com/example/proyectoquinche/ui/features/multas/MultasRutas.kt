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

    fun detalle(multaId: String): String = "multas/$multaId/detalle"

    fun pago(comuneroId: String, multaId: String? = null): String =
        if (multaId == null) "multas/pago/$comuneroId" else "multas/pago/$comuneroId?multaId=$multaId"

    fun delComunero(comuneroId: String): String = "multas/comunero/$comuneroId"
}
