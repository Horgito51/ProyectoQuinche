package com.example.proyectoquinche.data.remote.mapper

import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import org.json.JSONObject

/** Conversión entre filas JSON de Supabase y entidades Room del módulo de multas y pagos. */

fun JSONObject.toAnulacionMultaEntity() = AnulacionMultaEntity(
    anulacionId = getString("anulacion_id"),
    multaId = stringOrNull("multa_id"),
    asistenciaId = stringOrNull("asistencia_id"),
    esInasistencia = booleanOrNull("es_inasistencia"),
    motivo = getString("motivo"),
    fecha = getString("fecha").replace(' ', 'T').take(19),
    registradoPor = getString("registrado_por"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("anulacion_id")
)

/** [AnulacionMultaEntity.revisionDescartada] es solo local y no se envía. */
fun AnulacionMultaEntity.toJson(): JSONObject = JSONObject()
    .put("anulacion_id", anulacionId)
    .put("multa_id", multaId.orJsonNull())
    .put("asistencia_id", asistenciaId.orJsonNull())
    .put("es_inasistencia", esInasistencia.orJsonNull())
    .put("motivo", motivo)
    .put("fecha", fecha)
    .put("registrado_por", registradoPor)
