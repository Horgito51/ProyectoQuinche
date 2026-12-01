package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.AsistenciaParaMulta
import com.example.proyectoquinche.domain.model.MultaGenerada
import com.example.proyectoquinche.domain.model.MultaParaRevisar
import com.example.proyectoquinche.domain.model.MultasAfectadas
import com.example.proyectoquinche.domain.model.PlanMultas
import com.example.proyectoquinche.domain.model.ReglaParaMulta
import com.example.proyectoquinche.util.TextNormalizer
import java.util.UUID

/** Motivos de regla_multa que la app aplica automáticamente desde la asistencia. */
enum class MotivoMultaAutomatica(val motivo: String, val esInasistencia: Boolean) {
    INASISTENCIA_ASAMBLEA("Inasistencia a asamblea", true),
    INASISTENCIA_MINGA("Inasistencia a minga", true),
    INASISTENCIA_VOTACION("Inasistencia a votación", true),
    ATRASO_REITERADO("Atraso reiterado", false);

    companion object {
        /** Compara sin tildes ni mayúsculas: "Inasistencia a votacion" también coincide. */
        fun from(motivo: String): MotivoMultaAutomatica? {
            val normalizado = TextNormalizer.normalize(motivo)
            return entries.firstOrNull { TextNormalizer.normalize(it.motivo) == normalizado }
        }

        fun inasistenciaPara(tipo: TipoEvento?): MotivoMultaAutomatica? = when (tipo) {
            TipoEvento.ASAMBLEA -> INASISTENCIA_ASAMBLEA
            TipoEvento.MINGA -> INASISTENCIA_MINGA
            TipoEvento.VOTACION -> INASISTENCIA_VOTACION
            TipoEvento.REUNION, TipoEvento.COMUNICADO, null -> null
        }
    }
}

/**
 * Calcula qué multas automáticas crear y cuáles borrar al guardar la asistencia
 * de un evento. No depende de Android ni de Room para poder probarse sola.
 *
 * - FALTA en ASAMBLEA, MINGA o VOTACION: multa por inasistencia con la regla vigente
 *   en la fecha del evento, ligada a esa asistencia.
 * - ATRASO: cada [ATRASOS_PARA_MULTA] atrasos después de la última multa por atraso
 *   reiterado generan una multa, ligada a la asistencia que completa la cuenta.
 * - REUNION y COMUNICADO no generan multas ni cuentan atrasos.
 *
 * Una multa es automática si está ligada a una asistencia y su regla es uno de los
 * [MotivoMultaAutomatica]. Solo se borran las automáticas sin abonos; las multas
 * con abonos nunca se tocan.
 */
class GenerarMultasUseCase(
    private val nuevoId: () -> String = { UUID.randomUUID().toString() }
) {

    /**
     * @param asistencias asistencias del evento y todo el historial de sus comuneros.
     * @param multas multas de los comuneros del evento.
     * @param recalcularEvento true cuando cambió el tipo o la fecha del evento: se
     *   regeneran todas sus multas automáticas sin abonos.
     */
    operator fun invoke(
        eventoId: String,
        asistencias: List<AsistenciaParaMulta>,
        multas: List<MultaParaRevisar>,
        reglas: List<ReglaParaMulta>,
        recalcularEvento: Boolean = false
    ): PlanMultas {
        val asistenciaPorId = asistencias.associateBy { it.asistenciaId }
        val motivoDeRegla = motivosPorRegla(reglas)
        val delEvento = asistencias.filter { it.eventoId == eventoId }

        val borrar = mutableListOf<String>()
        val conservadas = mutableListOf<String>()
        for (multa in automaticasDelEvento(eventoId, asistenciaPorId, multas, motivoDeRegla)) {
            val asistencia = asistenciaPorId.getValue(requireNotNull(multa.asistenciaId))
            val corresponde = corresponde(motivoDeRegla.getValue(multa.reglaId), asistencia)
            if (corresponde && !recalcularEvento) continue
            when {
                !multa.tieneAbonos -> borrar += multa.multaId
                !corresponde -> conservadas += multa.multaId
            }
        }

        val vigentes = multas.filterNot { it.multaId in borrar }
        val crear = mutableListOf<MultaGenerada>()
        val sinRegla = mutableSetOf<String>()

        fun generar(motivo: MotivoMultaAutomatica, asistencia: AsistenciaParaMulta) {
            val fecha = soloFecha(asistencia.eventoFecha)
            val regla = reglaVigente(reglas, motivo, fecha)
            if (regla == null) {
                sinRegla += motivo.motivo
                return
            }
            crear += MultaGenerada(
                multaId = nuevoId(),
                comuneroId = asistencia.comuneroId,
                reglaId = regla.reglaId,
                asistenciaId = asistencia.asistenciaId,
                importeAplicado = regla.valorReferencial,
                fechaEmision = fecha
            )
        }

        for (asistencia in delEvento) {
            if (EstadoAsistencia.from(asistencia.estado) != EstadoAsistencia.FALTA) continue
            val motivo = MotivoMultaAutomatica.inasistenciaPara(TipoEvento.from(asistencia.eventoTipo)) ?: continue
            val yaTieneMulta = vigentes.any {
                it.asistenciaId == asistencia.asistenciaId && motivoDeRegla[it.reglaId]?.esInasistencia == true
            }
            if (!yaTieneMulta) generar(motivo, asistencia)
        }

        for (comuneroId in delEvento.map { it.comuneroId }.distinct()) {
            val ultimaMulta = vigentes
                .filter { it.comuneroId == comuneroId && motivoDeRegla[it.reglaId] == MotivoMultaAutomatica.ATRASO_REITERADO }
                .maxOfOrNull { multa ->
                    asistenciaPorId[multa.asistenciaId]?.let { Posicion(it.eventoFecha, it.asistenciaId) }
                        ?: Posicion(multa.fechaEmision + FIN_DEL_DIA, "")
                }
            val pendientes = asistencias
                .filter { it.comuneroId == comuneroId && cuentaComoAtraso(it) }
                .sortedBy { Posicion(it.eventoFecha, it.asistenciaId) }
                .filter { ultimaMulta == null || Posicion(it.eventoFecha, it.asistenciaId) > ultimaMulta }
            for (i in ATRASOS_PARA_MULTA - 1 until pendientes.size step ATRASOS_PARA_MULTA) {
                generar(MotivoMultaAutomatica.ATRASO_REITERADO, pendientes[i])
            }
        }

        return PlanMultas(crear, borrar, conservadas, sinRegla)
    }

    /** Multas automáticas del evento, para avisar antes de cambiar su tipo o fecha. */
    fun multasAfectadas(
        eventoId: String,
        asistencias: List<AsistenciaParaMulta>,
        multas: List<MultaParaRevisar>,
        reglas: List<ReglaParaMulta>
    ): MultasAfectadas {
        val afectadas = automaticasDelEvento(
            eventoId, asistencias.associateBy { it.asistenciaId }, multas, motivosPorRegla(reglas)
        )
        val conAbonos = afectadas.count { it.tieneAbonos }
        return MultasAfectadas(sinAbonos = afectadas.size - conAbonos, conAbonos = conAbonos)
    }

    private fun motivosPorRegla(reglas: List<ReglaParaMulta>): Map<String, MotivoMultaAutomatica> =
        reglas.mapNotNull { regla -> MotivoMultaAutomatica.from(regla.motivo)?.let { regla.reglaId to it } }.toMap()

    private fun automaticasDelEvento(
        eventoId: String,
        asistenciaPorId: Map<String, AsistenciaParaMulta>,
        multas: List<MultaParaRevisar>,
        motivoDeRegla: Map<String, MotivoMultaAutomatica>
    ): List<MultaParaRevisar> = multas.filter { multa ->
        multa.reglaId in motivoDeRegla &&
            asistenciaPorId[multa.asistenciaId]?.let { it.eventoId == eventoId && it.comuneroId == multa.comuneroId } == true
    }

    private fun corresponde(motivo: MotivoMultaAutomatica, asistencia: AsistenciaParaMulta): Boolean =
        if (motivo == MotivoMultaAutomatica.ATRASO_REITERADO) {
            cuentaComoAtraso(asistencia)
        } else {
            EstadoAsistencia.from(asistencia.estado) == EstadoAsistencia.FALTA &&
                MotivoMultaAutomatica.inasistenciaPara(TipoEvento.from(asistencia.eventoTipo)) == motivo
        }

    private fun cuentaComoAtraso(asistencia: AsistenciaParaMulta): Boolean =
        EstadoAsistencia.from(asistencia.estado) == EstadoAsistencia.ATRASO &&
            MotivoMultaAutomatica.inasistenciaPara(TipoEvento.from(asistencia.eventoTipo)) != null

    private fun reglaVigente(
        reglas: List<ReglaParaMulta>,
        motivo: MotivoMultaAutomatica,
        fecha: String
    ): ReglaParaMulta? = reglas
        .filter { regla ->
            MotivoMultaAutomatica.from(regla.motivo) == motivo &&
                soloFecha(regla.vigenteDesde) <= fecha &&
                (regla.vigenteHasta == null || soloFecha(regla.vigenteHasta) >= fecha)
        }
        .maxByOrNull { soloFecha(it.vigenteDesde) }

    private fun soloFecha(isoFecha: String): String = isoFecha.take(10)

    /** Orden cronológico de una asistencia; el id desempata eventos a la misma hora. */
    private data class Posicion(val fecha: String, val id: String) : Comparable<Posicion> {
        override fun compareTo(other: Posicion): Int = compareValuesBy(this, other, { it.fecha }, { it.id })
    }

    companion object {
        /** Atrasos (en asamblea, minga o votación) que generan una multa por atraso reiterado. */
        const val ATRASOS_PARA_MULTA = 3

        /** Una multa sin asistencia ligada cuenta como emitida al final de su día. */
        private const val FIN_DEL_DIA = "T23:59:59"
    }
}
