package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.AsistenciaEntity
import com.example.proyectoquinche.data.local.relation.AsistenciaDetalleRow
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.AsistenciaFila
import com.example.proyectoquinche.domain.model.AsistenciaParaMulta
import kotlinx.coroutines.flow.Flow

@Dao
interface AsistenciaDao {

    /**
     * Control de asistencia de un evento: todos los comuneros ACTIVOS y, además,
     * los que ya tienen registro en ese evento aunque hoy estén inactivos.
     */
    @Query(
        """
        SELECT c.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero,
               a.asistencia_id AS asistenciaId, a.estado,
               (SELECT SUM(m.importe_aplicado) FROM multa m WHERE m.asistencia_id = a.asistencia_id) AS multaImporte
        FROM comunero c
        JOIN persona p ON p.persona_id = c.persona_id
        LEFT JOIN asistencia a ON a.comunero_id = c.comunero_id AND a.evento_id = :eventoId
        WHERE c.estado = 'ACTIVO' OR a.asistencia_id IS NOT NULL
        ORDER BY p.nombres COLLATE NOCASE, p.apellidos COLLATE NOCASE
        """
    )
    fun observeControl(eventoId: String): Flow<List<AsistenciaFila>>

    @Query("SELECT * FROM asistencia WHERE evento_id = :eventoId")
    suspend fun getByEvento(eventoId: String): List<AsistenciaEntity>

    /** Historial completo de los comuneros registrados en el evento, para calcular multas. */
    @Query(
        """
        SELECT a.asistencia_id AS asistenciaId, a.comunero_id AS comuneroId, a.evento_id AS eventoId,
               e.fecha AS eventoFecha, e.tipo AS eventoTipo, a.estado
        FROM asistencia a
        JOIN evento e ON e.evento_id = a.evento_id
        WHERE a.comunero_id IN (SELECT comunero_id FROM asistencia WHERE evento_id = :eventoId)
        """
    )
    suspend fun getParaMultas(eventoId: String): List<AsistenciaParaMulta>

    @Query("SELECT * FROM asistencia WHERE asistencia_id = :asistenciaId LIMIT 1")
    suspend fun getById(asistenciaId: String): AsistenciaEntity?

    @Query(
        """
        SELECT a.asistencia_id AS asistenciaId, a.evento_id AS eventoId, a.comunero_id AS comuneroId,
               p.nombres, p.apellidos, c.codigo_comunero AS codigoComunero, a.estado
        FROM asistencia a
        JOIN comunero c ON c.comunero_id = a.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        WHERE a.asistencia_id = :asistenciaId
        LIMIT 1
        """
    )
    suspend fun getDetalle(asistenciaId: String): AsistenciaDetalleRow?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(asistencia: AsistenciaEntity)

    @Update
    suspend fun update(asistencia: AsistenciaEntity)

    @Upsert
    suspend fun upsertAll(asistencias: List<AsistenciaEntity>)

    @Query("SELECT * FROM asistencia WHERE syncStatus IN (:statuses)")
    suspend fun getBySyncStatuses(statuses: List<SyncStatus>): List<AsistenciaEntity>

    @Query("SELECT asistencia_id FROM asistencia WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsyncedIds(): List<String>

    @Query(
        "UPDATE asistencia SET syncStatus = 'SYNCED', remoteId = asistencia_id " +
            "WHERE asistencia_id = :asistenciaId AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(asistenciaId: String, updatedAt: Long)

    @Query("UPDATE asistencia SET syncStatus = :status WHERE asistencia_id IN (:ids)")
    suspend fun updateSyncStatus(ids: List<String>, status: SyncStatus)

    /**
     * Vuelve a subir asistencias cuyas multas cambiaron sin cambiar su estado
     * (p. ej. al recalcular por tipo o fecha del evento), para que el push
     * revise también las multas del servidor.
     */
    @Query("UPDATE asistencia SET syncStatus = 'PENDING', updatedAt = :updatedAt WHERE asistencia_id IN (:ids)")
    suspend fun marcarPendientes(ids: List<String>, updatedAt: Long)

    @Query("SELECT asistencia_id FROM asistencia")
    suspend fun getAllIds(): List<String>

    @Query("SELECT COUNT(*) FROM asistencia WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>
}
