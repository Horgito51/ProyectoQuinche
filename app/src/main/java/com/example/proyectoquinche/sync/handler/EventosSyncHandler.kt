package com.example.proyectoquinche.sync.handler

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AsistenciaEntity
import com.example.proyectoquinche.data.remote.SupabaseClient
import com.example.proyectoquinche.data.remote.mapper.stringOrNull
import com.example.proyectoquinche.data.remote.mapper.toAplicacionPagoMultaEntity
import com.example.proyectoquinche.data.remote.mapper.toAsistenciaEntity
import com.example.proyectoquinche.data.remote.mapper.toEventoEntity
import com.example.proyectoquinche.data.remote.mapper.toJson
import com.example.proyectoquinche.data.remote.mapper.toMultaEntity
import com.example.proyectoquinche.data.remote.mapper.toReglaMultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.sync.SyncHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Bloque 3 del esquema: eventos, asistencias y multas.
 * Sube evento, asistencia y multa; descarga además regla_multa y
 * aplicacion_pago_multa (esta última solo para saber qué multas tienen abonos).
 * Debe registrarse después de [PadronSyncHandler] porque depende de comunero y usuario.
 */
class EventosSyncHandler(
    private val db: AppDatabase,
    private val client: SupabaseClient
) : SyncHandler {

    private val eventoDao = db.eventoDao()
    private val asistenciaDao = db.asistenciaDao()
    private val multaDao = db.multaDao()

    override fun observePendingCount(): Flow<Int> = combine(
        eventoDao.observePendingCount(),
        asistenciaDao.observePendingCount(),
        multaDao.observePendingCount()
    ) { eventos, asistencias, multas -> eventos + asistencias + multas }

    override suspend fun push() {
        pushEventos()
        pushAsistencias()
        pushMultas()
    }

    private suspend fun pushEventos() {
        val eventos = eventoDao.getBySyncStatuses(PENDIENTES)
        if (eventos.isEmpty()) return
        marcarErrorSiFalla({ eventoDao.updateSyncStatus(eventos.map { it.eventoId }, SyncStatus.ERROR) }) {
            client.upsert("evento", eventos.map { it.toJson() }, onConflict = "evento_id")
        }
        eventos.forEach { eventoDao.markSynced(it.eventoId, it.updatedAt) }
    }

    /**
     * Después de subir las asistencias se borran en el servidor las multas ligadas a
     * ellas que ya no existen en el dispositivo (justificadas, falta que pasó a
     * asiste o atraso, recalculadas). Nunca se borra una multa con abonos en el
     * servidor ni una multa sin asistencia_id.
     */
    private suspend fun pushAsistencias() {
        val asistencias = asistenciaDao.getBySyncStatuses(PENDIENTES)
        if (asistencias.isEmpty()) return
        val ids = asistencias.map { it.asistenciaId }

        val huerfanas = marcarErrorSiFalla({ asistenciaDao.updateSyncStatus(ids, SyncStatus.ERROR) }) {
            client.upsert("asistencia", asistencias.map { it.toJson() }, onConflict = "asistencia_id")
            multasHuerfanasEnServidor(asistencias)
        }

        for (asistencia in asistencias) {
            val multaIds = huerfanas[asistencia.asistenciaId].orEmpty()
            if (multaIds.isNotEmpty()) {
                marcarErrorSiFalla({ asistenciaDao.updateSyncStatus(listOf(asistencia.asistenciaId), SyncStatus.ERROR) }) {
                    client.delete(
                        "multa",
                        "asistencia_id=eq.${asistencia.asistenciaId}&multa_id=in.(${multaIds.joinToString(",")})"
                    )
                }
            }
            asistenciaDao.markSynced(asistencia.asistenciaId, asistencia.updatedAt)
        }
    }

    /**
     * asistencia_id → multa_id de las multas del servidor ligadas a [asistencias] que
     * ya no están en el dispositivo y no tienen abonos registrados en el servidor.
     */
    private suspend fun multasHuerfanasEnServidor(asistencias: List<AsistenciaEntity>): Map<String, List<String>> {
        val subidas = asistencias.map { it.asistenciaId }.toSet()
        val locales = multaDao.getAllIds().toSet()
        val candidatas = client.selectAll("multa", orderBy = "multa_id", columns = "multa_id,asistencia_id")
            .mapNotNull { fila ->
                val asistenciaId = fila.stringOrNull("asistencia_id") ?: return@mapNotNull null
                val multaId = fila.getString("multa_id")
                if (asistenciaId in subidas && multaId !in locales) asistenciaId to multaId else null
            }
        if (candidatas.isEmpty()) return emptyMap()

        val conAbonos = client.selectAll(
            "aplicacion_pago_multa", orderBy = "movimiento_id,multa_id", columns = "multa_id,importe_aplicado"
        )
            .filter { it.getDouble("importe_aplicado") > 0 }
            .map { it.getString("multa_id") }
            .toSet()
        return candidatas
            .filterNot { (_, multaId) -> multaId in conAbonos }
            .groupBy({ it.first }, { it.second })
    }

    private suspend fun pushMultas() {
        val multas = multaDao.getBySyncStatuses(PENDIENTES)
        if (multas.isEmpty()) return
        marcarErrorSiFalla({ multaDao.updateSyncStatus(multas.map { it.multaId }, SyncStatus.ERROR) }) {
            client.upsert("multa", multas.map { it.toJson() }, onConflict = "multa_id")
        }
        multas.forEach { multaDao.markSynced(it.multaId, it.updatedAt) }
    }

    override suspend fun pull() {
        val reglas = client.selectAll("regla_multa", orderBy = "regla_id").map { it.toReglaMultaEntity() }
        val eventos = client.selectAll("evento", orderBy = "evento_id").map { it.toEventoEntity() }
        val asistencias = client.selectAll("asistencia", orderBy = "asistencia_id").map { it.toAsistenciaEntity() }
        val multas = client.selectAll("multa", orderBy = "multa_id").map { it.toMultaEntity() }
        val aplicaciones = client.selectAll("aplicacion_pago_multa", orderBy = "movimiento_id,multa_id")
            .map { it.toAplicacionPagoMultaEntity() }

        // Los cambios locales aún no subidos prevalecen sobre lo descargado.
        db.withTransaction {
            val eventosLocales = eventoDao.getUnsyncedIds().toSet()
            val asistenciasLocales = asistenciaDao.getBySyncStatuses(PENDIENTES)
            val idsAsistenciasLocales = asistenciasLocales.map { it.asistenciaId }.toSet()
            // Una asistencia local sin subir ocupa el par (evento, comunero) del índice único.
            val paresLocales = asistenciasLocales.map { it.eventoId to it.comuneroId }.toSet()
            val multasLocales = multaDao.getUnsyncedIds().toSet()

            db.reglaMultaDao().upsertAll(reglas)
            eventoDao.upsertAll(eventos.filterNot { it.eventoId in eventosLocales })
            asistenciaDao.upsertAll(
                asistencias.filterNot { it.asistenciaId in idsAsistenciasLocales || (it.eventoId to it.comuneroId) in paresLocales }
            )

            // Para que desaparezcan las multas borradas en otro dispositivo.
            multaDao.deleteSynced()
            val asistenciasConocidas = asistenciaDao.getAllIds().toSet()
            multaDao.upsertAll(
                multas.filter { multa ->
                    multa.multaId !in multasLocales &&
                        (multa.asistenciaId == null ||
                            (multa.asistenciaId in asistenciasConocidas && multa.asistenciaId !in idsAsistenciasLocales))
                }
            )

            db.aplicacionPagoMultaDao().deleteAll()
            db.aplicacionPagoMultaDao().upsertAll(aplicaciones)
        }
    }

    private suspend fun <T> marcarErrorSiFalla(marcarError: suspend () -> Unit, bloque: suspend () -> T): T {
        try {
            return bloque()
        } catch (e: Exception) {
            marcarError()
            throw e
        }
    }

    private companion object {
        val PENDIENTES = listOf(SyncStatus.PENDING, SyncStatus.ERROR)
    }
}
