package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.EventoEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.EventoResumen
import kotlinx.coroutines.flow.Flow

@Dao
interface EventoDao {

    @Query(
        """
        SELECT e.evento_id AS eventoId, e.fecha, e.tipo, e.descripcion, e.syncStatus,
               COALESCE(SUM(CASE WHEN a.estado = 'ASISTE' THEN 1 ELSE 0 END), 0) AS asisten,
               COALESCE(SUM(CASE WHEN a.estado = 'ATRASO' THEN 1 ELSE 0 END), 0) AS atrasos,
               COALESCE(SUM(CASE WHEN a.estado = 'FALTA' THEN 1 ELSE 0 END), 0) AS faltas,
               COALESCE(SUM(CASE WHEN a.estado = 'JUSTIFICADO' THEN 1 ELSE 0 END), 0) AS justificados
        FROM evento e
        LEFT JOIN asistencia a ON a.evento_id = e.evento_id
        GROUP BY e.evento_id
        ORDER BY e.fecha DESC
        """
    )
    fun observeResumenes(): Flow<List<EventoResumen>>

    @Query(
        """
        SELECT e.evento_id AS eventoId, e.fecha, e.tipo, e.descripcion, e.syncStatus,
               COALESCE(SUM(CASE WHEN a.estado = 'ASISTE' THEN 1 ELSE 0 END), 0) AS asisten,
               COALESCE(SUM(CASE WHEN a.estado = 'ATRASO' THEN 1 ELSE 0 END), 0) AS atrasos,
               COALESCE(SUM(CASE WHEN a.estado = 'FALTA' THEN 1 ELSE 0 END), 0) AS faltas,
               COALESCE(SUM(CASE WHEN a.estado = 'JUSTIFICADO' THEN 1 ELSE 0 END), 0) AS justificados
        FROM evento e
        LEFT JOIN asistencia a ON a.evento_id = e.evento_id
        WHERE e.evento_id = :eventoId
        GROUP BY e.evento_id
        """
    )
    fun observeResumen(eventoId: String): Flow<EventoResumen?>

    @Query("SELECT * FROM evento WHERE evento_id = :eventoId LIMIT 1")
    suspend fun getById(eventoId: String): EventoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(evento: EventoEntity)

    @Update
    suspend fun update(evento: EventoEntity)

    @Upsert
    suspend fun upsertAll(eventos: List<EventoEntity>)

    @Query("SELECT * FROM evento WHERE syncStatus IN (:statuses)")
    suspend fun getBySyncStatuses(statuses: List<SyncStatus>): List<EventoEntity>

    @Query("SELECT evento_id FROM evento WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsyncedIds(): List<String>

    @Query(
        "UPDATE evento SET syncStatus = 'SYNCED', remoteId = evento_id " +
            "WHERE evento_id = :eventoId AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(eventoId: String, updatedAt: Long)

    @Query("UPDATE evento SET syncStatus = :status WHERE evento_id IN (:ids)")
    suspend fun updateSyncStatus(ids: List<String>, status: SyncStatus)

    @Query("SELECT COUNT(*) FROM evento WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>
}
