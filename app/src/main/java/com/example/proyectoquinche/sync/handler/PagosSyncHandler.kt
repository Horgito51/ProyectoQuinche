package com.example.proyectoquinche.sync.handler

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.remote.RemoteException
import com.example.proyectoquinche.data.remote.SupabaseClient
import com.example.proyectoquinche.data.remote.mapper.toAnulacionMultaEntity
import com.example.proyectoquinche.data.remote.mapper.toJson
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.sync.SyncHandler
import kotlinx.coroutines.flow.Flow

/**
 * Módulo de multas y pagos: sube y descarga anulacion_multa (en el paso 3 se
 * suman los pagos). Debe registrarse DESPUÉS de [EventosSyncHandler]: las
 * anulaciones apuntan a multas y asistencias que ese handler sube primero.
 *
 * Un fallo aquí detiene toda la sincronización (SyncManager no llega a los pull),
 * por eso los conflictos esperables se resuelven sin lanzar excepción.
 */
class PagosSyncHandler(
    private val db: AppDatabase,
    private val client: SupabaseClient
) : SyncHandler {

    private val dao = db.multasPagosDao()

    override fun observePendingCount(): Flow<Int> = dao.observeAnulacionesPendientes()

    override suspend fun push() {
        dao.desvincularPendientesSinMulta()
        val pendientes = dao.getAnulacionesBySyncStatuses(PENDIENTES)
        if (pendientes.isEmpty()) return
        try {
            client.upsert(TABLA, pendientes.map { it.toJson() }, onConflict = "anulacion_id")
            pendientes.forEach { dao.markAnulacionSynced(it.anulacionId, it.updatedAt) }
        } catch (e: RemoteException) {
            if (!e.esDuplicado()) {
                dao.updateAnulacionesSyncStatus(pendientes.map { it.anulacionId }, SyncStatus.ERROR)
                throw e
            }
            // Otro dispositivo ya canceló alguna de estas multas: se sube una por una.
            pendientes.forEach { subirUna(it) }
        } catch (e: Exception) {
            dao.updateAnulacionesSyncStatus(pendientes.map { it.anulacionId }, SyncStatus.ERROR)
            throw e
        }
    }

    private suspend fun subirUna(anulacion: AnulacionMultaEntity) {
        try {
            client.upsert(TABLA, listOf(anulacion.toJson()), onConflict = "anulacion_id")
            dao.markAnulacionSynced(anulacion.anulacionId, anulacion.updatedAt)
        } catch (e: RemoteException) {
            if (!e.esDuplicado()) {
                dao.updateAnulacionesSyncStatus(listOf(anulacion.anulacionId), SyncStatus.ERROR)
                throw e
            }
            // La multa (o la falta) ya está cancelada en el servidor: se descarta la
            // copia local y en el pull baja la anulación que ganó.
            dao.deleteAnulacion(anulacion.anulacionId)
        }
    }

    override suspend fun pull() {
        val remotas = client.selectAll(TABLA, orderBy = "anulacion_id").map { it.toAnulacionMultaEntity() }
        db.withTransaction {
            // Los cambios locales aún no subidos prevalecen sobre lo descargado.
            val pendientes = dao.getAnulacionesBySyncStatuses(PENDIENTES)
            val ids = pendientes.map { it.anulacionId }.toSet()
            val multas = pendientes.mapNotNull { it.multaId }.toSet()
            val faltas = pendientes.filter { it.asistenciaId != null }.map { it.asistenciaId to it.esInasistencia }.toSet()
            val descartadas = dao.getRevisionesDescartadas().toSet()

            dao.deleteAnulacionesSynced()
            dao.upsertAnulaciones(
                remotas
                    .filterNot { remota ->
                        remota.anulacionId in ids ||
                            (remota.multaId != null && remota.multaId in multas) ||
                            (remota.asistenciaId != null && (remota.asistenciaId to remota.esInasistencia) in faltas)
                    }
                    .map { it.copy(revisionDescartada = it.anulacionId in descartadas) }
            )
        }
    }

    /** PostgREST responde 409 con código 23505 cuando se viola una restricción única. */
    private fun RemoteException.esDuplicado(): Boolean =
        httpCode == 409 && message.orEmpty().contains("23505")

    private companion object {
        const val TABLA = "anulacion_multa"
        val PENDIENTES = listOf(SyncStatus.PENDING, SyncStatus.ERROR)
    }
}
