package com.example.proyectoquinche.domain.model

import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.enums.TipoEvento

/** Fila del listado de eventos con los contadores de su asistencia. */
data class EventoResumen(
    val eventoId: String,
    /** ISO-8601 sin zona, tal como lo entrega el servidor (p. ej. "2026-10-04T10:15:00"). */
    val fecha: String,
    val tipo: String,
    val descripcion: String?,
    val asisten: Int,
    val atrasos: Int,
    val faltas: Int,
    val justificados: Int,
    val syncStatus: SyncStatus
) {
    val tipoEvento: TipoEvento? get() = TipoEvento.from(tipo)
    val registrados: Int get() = asisten + atrasos + faltas + justificados
}

/** Datos capturados en el formulario de registro / edición de un evento. */
data class EventoForm(
    val eventoId: String?,
    /** Fecha y hora en ISO-8601 sin zona ("yyyy-MM-ddTHH:mm:ss"). */
    val fecha: String,
    val tipo: TipoEvento?,
    val descripcion: String
)

enum class CampoEvento { FECHA, TIPO }

/** Un comunero en el control de asistencia de un evento, con su registro si ya existe. */
data class AsistenciaFila(
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val asistenciaId: String?,
    val estado: String?,
    /** Suma de las multas ligadas a esta asistencia; null si no tiene. */
    val multaImporte: Double?
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
    val estadoAsistencia: EstadoAsistencia? get() = EstadoAsistencia.from(estado)
}

/** Asistencia guardada con el comunero y las multas ligadas a ella. */
data class DetalleAsistencia(
    val asistenciaId: String,
    val eventoId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val estado: String,
    val multas: List<MultaDeAsistencia>
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
    val estadoAsistencia: EstadoAsistencia? get() = EstadoAsistencia.from(estado)
}

/** Multa ligada a una asistencia con lo abonado según aplicacion_pago_multa. */
data class MultaDeAsistencia(
    val multaId: String,
    val motivo: String,
    val importeAplicado: Double,
    val abonado: Double
) {
    val tieneAbonos: Boolean get() = abonado > 0
}
