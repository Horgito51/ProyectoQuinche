package com.example.proyectoquinche.domain.repository

import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.model.AsistenciaFila
import com.example.proyectoquinche.domain.model.CampoEvento
import com.example.proyectoquinche.domain.model.DetalleAsistencia
import com.example.proyectoquinche.domain.model.EventoForm
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.domain.model.MultasAfectadas
import com.example.proyectoquinche.domain.model.PlanMultas
import kotlinx.coroutines.flow.Flow

interface EventoRepository {

    /** Eventos del más reciente al más antiguo, con sus contadores de asistencia. */
    fun observeEventos(): Flow<List<EventoResumen>>

    fun observeEvento(eventoId: String): Flow<EventoResumen?>

    /** Datos del evento para precargar el formulario de edición. */
    suspend fun getEventoForm(eventoId: String): EventoForm?

    /**
     * Valida y guarda en Room (estado PENDING) y agenda la sincronización.
     * Si cambian el tipo o la fecha, en la misma transacción se regeneran las
     * multas automáticas sin abonos del evento.
     * Devuelve el evento_id guardado o los errores por campo.
     */
    suspend fun guardarEvento(form: EventoForm): GuardarEventoResult

    /** Multas automáticas que se recalcularían si cambian el tipo o la fecha del evento. */
    suspend fun multasAfectadasPorCambio(eventoId: String): MultasAfectadas

    /** Comuneros del control de asistencia del evento, con su registro si ya existe. */
    fun observeControlAsistencia(eventoId: String): Flow<List<AsistenciaFila>>

    /**
     * Guarda en una sola transacción los estados marcados (comunero_id → estado)
     * y las multas automáticas que resultan. Solo se escriben los registros nuevos
     * o modificados, en estado PENDING.
     */
    suspend fun guardarAsistencia(
        eventoId: String,
        estados: Map<String, EstadoAsistencia>,
        registradoPor: String
    ): PlanMultas

    suspend fun detalleAsistencia(asistenciaId: String): DetalleAsistencia?

    /**
     * Marca como JUSTIFICADO una asistencia en FALTA o ATRASO y borra en la misma
     * transacción sus multas automáticas. No se permite si alguna tiene abonos.
     */
    suspend fun justificar(asistenciaId: String, registradoPor: String): JustificarResult
}

sealed interface JustificarResult {
    data class Justificado(val multasEliminadas: Int) : JustificarResult
    data class NoPermitido(val motivo: String) : JustificarResult
}

sealed interface GuardarEventoResult {
    data class Guardado(val eventoId: String) : GuardarEventoResult
    data class Invalido(val errores: Map<CampoEvento, String>) : GuardarEventoResult
}
