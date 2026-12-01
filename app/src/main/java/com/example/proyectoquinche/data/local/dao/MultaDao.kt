package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.MultaDeAsistencia
import com.example.proyectoquinche.domain.model.MultaParaRevisar
import kotlinx.coroutines.flow.Flow

@Dao
interface MultaDao {

    @Query("SELECT * FROM multa WHERE comunero_id = :comuneroId ORDER BY fecha_emision DESC")
    fun observePorComunero(comuneroId: String): Flow<List<MultaEntity>>

    @Query("SELECT * FROM multa WHERE multa_id = :multaId LIMIT 1")
    suspend fun getById(multaId: String): MultaEntity?

    @Query("SELECT * FROM multa WHERE asistencia_id = :asistenciaId")
    suspend fun getByAsistencia(asistenciaId: String): List<MultaEntity>

    @Query(
        """
        SELECT m.multa_id AS multaId, r.motivo, m.importe_aplicado AS importeAplicado,
               COALESCE((
                   SELECT SUM(ap.importe_aplicado) FROM aplicacion_pago_multa ap WHERE ap.multa_id = m.multa_id
               ), 0) AS abonado
        FROM multa m
        JOIN regla_multa r ON r.regla_id = m.regla_id
        WHERE m.asistencia_id = :asistenciaId
        ORDER BY m.fecha_emision
        """
    )
    suspend fun getDeAsistencia(asistenciaId: String): List<MultaDeAsistencia>

    /** Multas de los comuneros registrados en el evento, indicando si tienen abonos. */
    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, m.regla_id AS reglaId,
               m.asistencia_id AS asistenciaId, m.fecha_emision AS fechaEmision,
               EXISTS(
                   SELECT 1 FROM aplicacion_pago_multa ap
                   WHERE ap.multa_id = m.multa_id AND ap.importe_aplicado > 0
               ) AS tieneAbonos
        FROM multa m
        WHERE m.comunero_id IN (SELECT comunero_id FROM asistencia WHERE evento_id = :eventoId)
        """
    )
    suspend fun getParaRevisar(eventoId: String): List<MultaParaRevisar>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(multa: MultaEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(multas: List<MultaEntity>)

    @Query("DELETE FROM multa WHERE multa_id IN (:multaIds)")
    suspend fun deleteByIds(multaIds: List<String>)

    @Query("DELETE FROM multa WHERE multa_id = :multaId")
    suspend fun deleteById(multaId: String)

    @Upsert
    suspend fun upsertAll(multas: List<MultaEntity>)

    @Query("SELECT * FROM multa WHERE syncStatus IN (:statuses)")
    suspend fun getBySyncStatuses(statuses: List<SyncStatus>): List<MultaEntity>

    @Query("SELECT multa_id FROM multa WHERE syncStatus != 'SYNCED'")
    suspend fun getUnsyncedIds(): List<String>

    @Query(
        "UPDATE multa SET syncStatus = 'SYNCED', remoteId = multa_id " +
            "WHERE multa_id = :multaId AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(multaId: String, updatedAt: Long)

    @Query("UPDATE multa SET syncStatus = :status WHERE multa_id IN (:ids)")
    suspend fun updateSyncStatus(ids: List<String>, status: SyncStatus)

    @Query("SELECT DISTINCT asistencia_id FROM multa WHERE multa_id IN (:multaIds) AND asistencia_id IS NOT NULL")
    suspend fun getAsistenciaIds(multaIds: List<String>): List<String>

    @Query("SELECT multa_id FROM multa")
    suspend fun getAllIds(): List<String>

    /**
     * Antes de aplicar una descarga completa se descartan las filas ya sincronizadas,
     * salvo las de asistencias con cambios locales sin subir: para esas, lo que hay
     * en el dispositivo prevalece.
     */
    @Query(
        """
        DELETE FROM multa
        WHERE syncStatus = 'SYNCED'
          AND (asistencia_id IS NULL
               OR asistencia_id NOT IN (SELECT asistencia_id FROM asistencia WHERE syncStatus != 'SYNCED'))
        """
    )
    suspend fun deleteSynced()

    @Query("SELECT COUNT(*) FROM multa WHERE syncStatus != 'SYNCED'")
    fun observePendingCount(): Flow<Int>
}
