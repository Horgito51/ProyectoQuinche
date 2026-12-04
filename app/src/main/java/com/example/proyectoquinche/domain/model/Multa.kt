package com.example.proyectoquinche.domain.model

import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.usecase.MotivoMultaAutomatica

/** Estado de pago de una multa, calculado a partir de lo abonado (no se guarda). */
enum class EstadoPagoMulta(val etiqueta: String) {
    PENDIENTE("Pendiente"),
    PARCIAL("Parcial"),
    PAGADA("Pagada");

    companion object {
        fun de(importe: Long, abonado: Long): EstadoPagoMulta = when {
            abonado <= 0 -> PENDIENTE
            abonado >= importe -> PAGADA
            else -> PARCIAL
        }
    }
}

/** Fila del listado de multas. Importes en centavos. */
data class MultaResumen(
    val multaId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val motivo: String,
    val importe: Long,
    val abonado: Long,
    /** "yyyy-MM-dd" */
    val fechaEmision: String,
    /** true si no está ligada a una asistencia (registrada por la tesorería). */
    val esManual: Boolean,
    val syncStatus: SyncStatus
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
    val saldo: Long get() = (importe - abonado).coerceAtLeast(0)
    val estado: EstadoPagoMulta get() = EstadoPagoMulta.de(importe, abonado)
}

/** Información completa de una multa. Importes en centavos. */
data class MultaDetalle(
    val multaId: String,
    val comuneroId: String,
    val nombres: String,
    val apellidos: String,
    val codigoComunero: String?,
    val motivo: String,
    val valorReferencial: Long,
    val importe: Long,
    val abonado: Long,
    val fechaEmision: String,
    /** Origen: null si es una multa manual. */
    val origen: OrigenMulta?,
    val syncStatus: SyncStatus
) {
    val nombreCompleto: String get() = "$nombres $apellidos".trim()
    val saldo: Long get() = (importe - abonado).coerceAtLeast(0)
    val estado: EstadoPagoMulta get() = EstadoPagoMulta.de(importe, abonado)
}

/** Asistencia y evento que generaron una multa automática. */
data class OrigenMulta(
    val asistenciaId: String,
    val estadoAsistencia: EstadoAsistencia?,
    /** ISO-8601 sin zona; null si el evento no está en el dispositivo. */
    val eventoFecha: String?,
    val eventoTipo: TipoEvento?,
    val eventoDescripcion: String?
)

/** Regla de multa que se puede elegir al registrar una multa manual. */
data class ReglaOpcion(
    val reglaId: String,
    val motivo: String,
    /** Centavos. */
    val valorReferencial: Long,
    /** "yyyy-MM-dd" */
    val vigenteDesde: String,
    val vigenteHasta: String?
) {
    /**
     * Las reglas de multas automáticas (inasistencias y atraso reiterado) no se
     * ofrecen en el registro manual: el módulo de eventos las genera solo y una
     * multa manual de atraso alteraría su conteo de atrasos.
     */
    val esAutomatica: Boolean get() = MotivoMultaAutomatica.from(motivo) != null

    fun vigenteEn(fecha: String): Boolean {
        val dia = fecha.take(10)
        return vigenteDesde.take(10) <= dia && (vigenteHasta == null || vigenteHasta.take(10) >= dia)
    }
}

/** Datos capturados en el formulario de multa manual. */
data class MultaForm(
    val comuneroId: String?,
    val reglaId: String?,
    /** "yyyy-MM-dd" */
    val fechaEmision: String,
    /** Texto tal como lo escribió el usuario ("10,50"). */
    val importe: String
)

enum class CampoMulta { COMUNERO, REGLA, FECHA, IMPORTE }

/** Multa manual ya validada, lista para guardarse. */
data class MultaValidada(
    val comuneroId: String,
    val reglaId: String,
    val fechaEmision: String,
    val importeCentavos: Long
)
