package com.example.proyectoquinche.data.remote.mapper

import com.example.proyectoquinche.data.local.entity.AplicacionPagoMultaEntity
import com.example.proyectoquinche.data.local.entity.AsistenciaEntity
import com.example.proyectoquinche.data.local.entity.EventoEntity
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.entity.ReglaMultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import org.json.JSONObject

/** Conversión entre filas JSON de Supabase (nombres del SQL) y entidades Room del módulo de eventos. */

fun JSONObject.toEventoEntity() = EventoEntity(
    eventoId = getString("evento_id"),
    fecha = getString("fecha"),
    tipo = getString("tipo"),
    descripcion = stringOrNull("descripcion"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("evento_id")
)

fun EventoEntity.toJson(): JSONObject = JSONObject()
    .put("evento_id", eventoId)
    .put("fecha", fecha)
    .put("tipo", tipo)
    .put("descripcion", descripcion.orJsonNull())

fun JSONObject.toAsistenciaEntity() = AsistenciaEntity(
    asistenciaId = getString("asistencia_id"),
    eventoId = getString("evento_id"),
    comuneroId = getString("comunero_id"),
    estado = getString("estado"),
    registradoPor = getString("registrado_por"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("asistencia_id")
)

fun AsistenciaEntity.toJson(): JSONObject = JSONObject()
    .put("asistencia_id", asistenciaId)
    .put("evento_id", eventoId)
    .put("comunero_id", comuneroId)
    .put("estado", estado)
    .put("registrado_por", registradoPor)

fun JSONObject.toReglaMultaEntity() = ReglaMultaEntity(
    reglaId = getString("regla_id"),
    motivo = getString("motivo"),
    valorReferencial = getDouble("valor_referencial"),
    vigenteDesde = getString("vigente_desde"),
    vigenteHasta = stringOrNull("vigente_hasta")
)

fun JSONObject.toMultaEntity() = MultaEntity(
    multaId = getString("multa_id"),
    comuneroId = getString("comunero_id"),
    reglaId = getString("regla_id"),
    asistenciaId = stringOrNull("asistencia_id"),
    importeAplicado = getDouble("importe_aplicado"),
    fechaEmision = getString("fecha_emision"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("multa_id")
)

fun MultaEntity.toJson(): JSONObject = JSONObject()
    .put("multa_id", multaId)
    .put("comunero_id", comuneroId)
    .put("regla_id", reglaId)
    .put("asistencia_id", asistenciaId.orJsonNull())
    .put("importe_aplicado", importeAplicado)
    .put("fecha_emision", fechaEmision)

fun JSONObject.toAplicacionPagoMultaEntity() = AplicacionPagoMultaEntity(
    movimientoId = getString("movimiento_id"),
    multaId = getString("multa_id"),
    importeAplicado = getDouble("importe_aplicado")
)
