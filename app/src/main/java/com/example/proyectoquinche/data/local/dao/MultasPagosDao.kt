package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.relation.AnulacionAsistenciaRow
import com.example.proyectoquinche.data.local.relation.MultaDetalleRow
import com.example.proyectoquinche.data.local.relation.MultaRow
import com.example.proyectoquinche.domain.enums.SyncStatus
import kotlinx.coroutines.flow.Flow

/**
 * Consultas del módulo de multas y pagos. Lee las tablas compartidas (multa,
 * regla_multa, aplicacion_pago_multa, comunero, persona, asistencia, evento)
 * sin modificar el MultaDao del módulo de eventos, y administra anulacion_multa.
 */
@Dao
interface MultasPagosDao {

    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero, r.motivo,
               m.importe_aplicado AS importe,
               COALESCE((
                   SELECT SUM(ap.importe_aplicado) FROM aplicacion_pago_multa ap WHERE ap.multa_id = m.multa_id
               ), 0) AS abonado,
               m.fecha_emision AS fechaEmision, m.asistencia_id AS asistenciaId, m.syncStatus
        FROM multa m
        JOIN comunero c ON c.comunero_id = m.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        JOIN regla_multa r ON r.regla_id = m.regla_id
        ORDER BY m.fecha_emision DESC, p.nombres COLLATE NOCASE, p.apellidos COLLATE NOCASE
        """
    )
    fun observeMultas(): Flow<List<MultaRow>>

    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero, m.regla_id AS reglaId, r.motivo,
               r.valor_referencial AS valorReferencial,
               m.importe_aplicado AS importe,
               COALESCE((
                   SELECT SUM(ap.importe_aplicado) FROM aplicacion_pago_multa ap WHERE ap.multa_id = m.multa_id
               ), 0) AS abonado,
               m.fecha_emision AS fechaEmision, m.asistencia_id AS asistenciaId,
               a.estado AS estadoAsistencia,
               e.fecha AS eventoFecha, e.tipo AS eventoTipo, e.descripcion AS eventoDescripcion,
               m.syncStatus
        FROM multa m
        JOIN comunero c ON c.comunero_id = m.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        JOIN regla_multa r ON r.regla_id = m.regla_id
        LEFT JOIN asistencia a ON a.asistencia_id = m.asistencia_id
        LEFT JOIN evento e ON e.evento_id = a.evento_id
        WHERE m.multa_id = :multaId
        LIMIT 1
        """
    )
    fun observeDetalle(multaId: String): Flow<MultaDetalleRow?>

    @Query("SELECT comunero_id FROM comunero WHERE estado = 'ACTIVO'")
    suspend fun getComunerosActivosIds(): List<String>

    /** La multa queda PENDING; la sube el push de multas del módulo de eventos. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMulta(multa: MultaEntity)

    /** Datos actuales de una multa para validar su cancelación (dentro de una transacción). */
    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero, r.motivo,
               m.importe_aplicado AS importe,
               COALESCE((
                   SELECT SUM(ap.importe_aplicado) FROM aplicacion_pago_multa ap WHERE ap.multa_id = m.multa_id
               ), 0) AS abonado,
               m.fecha_emision AS fechaEmision, m.asistencia_id AS asistenciaId, m.syncStatus
        FROM multa m
        JOIN comunero c ON c.comunero_id = m.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        JOIN regla_multa r ON r.regla_id = m.regla_id
        WHERE m.multa_id = :multaId
        LIMIT 1
        """
    )
    suspend fun getMulta(multaId: String): MultaRow?

    @Query(
        """
        SELECT TRIM(p.nombres || ' ' || p.apellidos)
        FROM usuario u JOIN persona p ON p.persona_id = u.persona_id
        WHERE u.usuario_id = :usuarioId
        """
    )
    suspend fun getNombreUsuario(usuarioId: String): String?

    // --- Anulaciones (cancelación de multas) ---------------------------------------

    @Query("SELECT * FROM anulacion_multa")
    fun observeAnulaciones(): Flow<List<AnulacionMultaEntity>>

    @Query("SELECT * FROM anulacion_multa")
    suspend fun getAnulaciones(): List<AnulacionMultaEntity>

    @Query("SELECT * FROM anulacion_multa WHERE anulacion_id = :anulacionId LIMIT 1")
    suspend fun getAnulacion(anulacionId: String): AnulacionMultaEntity?

    /** Anulaciones de multas automáticas con el comunero y el evento de su asistencia. */
    @Query(
        """
        SELECT an.anulacion_id AS anulacionId, a.comunero_id AS comuneroId, p.nombres, p.apellidos,
               e.fecha AS eventoFecha, e.tipo AS eventoTipo
        FROM anulacion_multa an
        JOIN asistencia a ON a.asistencia_id = an.asistencia_id
        JOIN comunero c ON c.comunero_id = a.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        LEFT JOIN evento e ON e.evento_id = a.evento_id
        """
    )
    fun observeAnulacionesConAsistencia(): Flow<List<AnulacionAsistenciaRow>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAnulacion(anulacion: AnulacionMultaEntity)

    @Update
    suspend fun updateAnulacion(anulacion: AnulacionMultaEntity)

    @Upsert
    suspend fun upsertAnulaciones(anulaciones: List<AnulacionMultaEntity>)

    @Query("DELETE FROM anulacion_multa WHERE anulacion_id = :anulacionId")
    suspend fun deleteAnulacion(anulacionId: String)

    @Query("UPDATE anulacion_multa SET revision_descartada = 1 WHERE anulacion_id = :anulacionId")
    suspend fun descartarRevision(anulacionId: String)

    @Query("SELECT anulacion_id FROM anulacion_multa WHERE revision_descartada = 1")
    suspend fun getRevisionesDescartadas(): List<String>

    // Sincronización

    @Query("SELECT * FROM anulacion_multa WHERE syncStatus IN (:statuses)")
    suspend fun getAnulacionesBySyncStatuses(statuses: List<SyncStatus>): List<AnulacionMultaEntity>

    /**
     * Antes de subir: si el módulo de eventos borró la multa, la anulación pendiente
     * deja de apuntarla (el servidor rechazaría la clave foránea). Sigue cancelando
     * por su asistencia y categoría.
     */
    @Query(
        """
        UPDATE anulacion_multa SET multa_id = NULL
        WHERE syncStatus != 'SYNCED' AND multa_id IS NOT NULL
              AND multa_id NOT IN (SELECT multa_id FROM multa)
        """
    )
    suspend fun desvincularPendientesSinMulta()

    @Query(
        "UPDATE anulacion_multa SET syncStatus = 'SYNCED', remoteId = anulacion_id " +
            "WHERE anulacion_id = :anulacionId AND updatedAt = :updatedAt"
    )
    suspend fun markAnulacionSynced(anulacionId: String, updatedAt: Long)

    @Query("UPDATE anulacion_multa SET syncStatus = :status WHERE anulacion_id IN (:ids)")
    suspend fun updateAnulacionesSyncStatus(ids: List<String>, status: SyncStatus)

    @Query("DELETE FROM anulacion_multa WHERE syncStatus = 'SYNCED'")
    suspend fun deleteAnulacionesSynced()

    @Query("SELECT COUNT(*) FROM anulacion_multa WHERE syncStatus != 'SYNCED'")
    fun observeAnulacionesPendientes(): Flow<Int>
}
