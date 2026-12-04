package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.relation.MultaDetalleRow
import com.example.proyectoquinche.data.local.relation.MultaRow
import kotlinx.coroutines.flow.Flow

/**
 * Consultas del módulo de multas y pagos. Lee las tablas compartidas (multa,
 * regla_multa, aplicacion_pago_multa, comunero, persona, asistencia, evento)
 * sin modificar el MultaDao del módulo de eventos.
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
}
