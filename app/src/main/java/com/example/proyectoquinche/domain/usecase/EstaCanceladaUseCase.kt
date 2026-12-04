package com.example.proyectoquinche.domain.usecase

/** Datos mínimos de una multa para decidir si está cancelada. */
data class MultaRef(
    val multaId: String,
    /** null en multas manuales. */
    val asistenciaId: String?,
    /** Motivo de su regla (decide la categoría de una multa automática). */
    val motivo: String
)

/** Datos mínimos de una fila de anulacion_multa. */
data class AnulacionRef(
    val anulacionId: String,
    val multaId: String?,
    val asistenciaId: String?,
    val esInasistencia: Boolean?
)

/**
 * Regla "¿está cancelada?" del módulo de multas. No depende de Android ni de Room.
 *
 * Una multa está cancelada si existe una anulación con su mismo multa_id, o, si es
 * automática, una anulación con su misma asistencia y la misma categoría
 * (inasistencia o atraso reiterado). Así, cuando el módulo de eventos regenera una
 * multa automática con otro multa_id (cambio de fecha o tipo del evento), la nueva
 * multa sigue cancelada. Las multas manuales solo se cancelan por multa_id.
 */
class EstaCanceladaUseCase {

    /** multa_id → anulacion_id que la cancela (solo las multas canceladas). */
    operator fun invoke(multas: List<MultaRef>, anulaciones: List<AnulacionRef>): Map<String, String> {
        val porMulta = anulaciones.filter { it.multaId != null }.associateBy { it.multaId }
        val porFalta = anulaciones
            .filter { it.asistenciaId != null && it.esInasistencia != null }
            .associateBy { it.asistenciaId to it.esInasistencia }
        val resultado = mutableMapOf<String, String>()
        for (multa in multas) {
            val anulacion = porMulta[multa.multaId]
                ?: falta(multa)?.let { porFalta[it] }
                ?: continue
            resultado[multa.multaId] = anulacion.anulacionId
        }
        return resultado
    }

    /** Anulaciones que hoy no cancelan ninguna de las [multas]. */
    fun huerfanas(multas: List<MultaRef>, anulaciones: List<AnulacionRef>): List<AnulacionRef> {
        val usadas = invoke(multas, anulaciones).values.toSet()
        return anulaciones.filterNot { it.anulacionId in usadas }
    }

    /** (asistencia_id, es_inasistencia) de una multa automática; null si es manual. */
    fun falta(multa: MultaRef): Pair<String, Boolean>? {
        val asistenciaId = multa.asistenciaId ?: return null
        val esInasistencia = categoria(multa.motivo) ?: return null
        return asistenciaId to esInasistencia
    }

    /** true = inasistencia, false = atraso reiterado, null = motivo no automático. */
    fun categoria(motivo: String): Boolean? = MotivoMultaAutomatica.from(motivo)?.esInasistencia
}
