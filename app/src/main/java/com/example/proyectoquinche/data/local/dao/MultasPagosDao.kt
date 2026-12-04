package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.local.entity.AplicacionPagoMultaEntity
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaDetalleEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaEntity
import com.example.proyectoquinche.data.local.relation.AnulacionAsistenciaRow
import com.example.proyectoquinche.data.local.relation.MultaDetalleRow
import com.example.proyectoquinche.data.local.relation.MultaRow
import com.example.proyectoquinche.data.local.relation.LineaPagoRow
import com.example.proyectoquinche.data.local.relation.PagoAplicadoRow
import com.example.proyectoquinche.data.local.relation.PagoResumenRow
import com.example.proyectoquinche.domain.enums.SyncStatus
import kotlinx.coroutines.flow.Flow

/**
 * Consultas del módulo de multas y pagos. Lee las tablas compartidas (multa,
 * regla_multa, aplicacion_pago_multa, comunero, persona, asistencia, evento)
 * sin modificar el MultaDao del módulo de eventos, y administra sus propias tablas:
 * anulacion_multa, pago_multa y pago_multa_detalle. Lo abonado se lee de
 * pago_multa_detalle (centavos), no de la copia de aplicacion_pago_multa de eventos.
 */
@Dao
interface MultasPagosDao {

    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero, r.motivo,
               m.importe_aplicado AS importe,
               COALESCE((
                   SELECT SUM(d.importe_centavos) FROM pago_multa_detalle d WHERE d.multa_id = m.multa_id
               ), 0) AS abonadoCentavos,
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
                   SELECT SUM(d.importe_centavos) FROM pago_multa_detalle d WHERE d.multa_id = m.multa_id
               ), 0) AS abonadoCentavos,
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
                   SELECT SUM(d.importe_centavos) FROM pago_multa_detalle d WHERE d.multa_id = m.multa_id
               ), 0) AS abonadoCentavos,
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

    // --- Pagos (movimientos tipo "Multa pagada") ------------------------------------

    /** Pagos aplicados a una multa, del más reciente al más antiguo. */
    @Query(
        """
        SELECT p.movimiento_id AS movimientoId, p.fecha, p.concepto,
               d.importe_centavos AS importeCentavos, p.monto_centavos AS montoCentavos,
               TRIM(pe.nombres || ' ' || pe.apellidos) AS registradoPorNombre, p.syncStatus
        FROM pago_multa_detalle d
        JOIN pago_multa p ON p.movimiento_id = d.movimiento_id
        LEFT JOIN usuario u ON u.usuario_id = p.registrado_por
        LEFT JOIN persona pe ON pe.persona_id = u.persona_id
        WHERE d.multa_id = :multaId
        ORDER BY p.fecha DESC
        """
    )
    fun observePagosDeMulta(multaId: String): Flow<List<PagoAplicadoRow>>

    // Sincronización

    @Query("SELECT * FROM pago_multa WHERE syncStatus IN (:statuses)")
    suspend fun getPagosBySyncStatuses(statuses: List<SyncStatus>): List<PagoMultaEntity>

    @Query("SELECT * FROM pago_multa_detalle WHERE movimiento_id IN (:movimientoIds)")
    suspend fun getDetalles(movimientoIds: List<String>): List<PagoMultaDetalleEntity>

    /** Detalles de los pagos que aún no se subieron. */
    @Query(
        "SELECT d.* FROM pago_multa_detalle d JOIN pago_multa p ON p.movimiento_id = d.movimiento_id " +
            "WHERE p.syncStatus != 'SYNCED'"
    )
    suspend fun getDetallesPendientes(): List<PagoMultaDetalleEntity>

    @Query(
        "UPDATE pago_multa SET syncStatus = 'SYNCED', remoteId = movimiento_id " +
            "WHERE movimiento_id = :movimientoId AND updatedAt = :updatedAt"
    )
    suspend fun markPagoSynced(movimientoId: String, updatedAt: Long)

    @Query("UPDATE pago_multa SET syncStatus = :status WHERE movimiento_id IN (:ids)")
    suspend fun updatePagosSyncStatus(ids: List<String>, status: SyncStatus)

    /**
     * Antes de aplicar una descarga: se borran los pagos ya sincronizados y los
     * detalles que no pertenecen a un pago pendiente (lo que está en el servidor
     * vuelve a bajar).
     */
    @Query(
        "DELETE FROM pago_multa_detalle WHERE movimiento_id NOT IN " +
            "(SELECT movimiento_id FROM pago_multa WHERE syncStatus != 'SYNCED')"
    )
    suspend fun deleteDetallesSincronizados()

    @Query("DELETE FROM pago_multa WHERE syncStatus = 'SYNCED'")
    suspend fun deletePagosSincronizados()

    @Upsert
    suspend fun upsertPagos(pagos: List<PagoMultaEntity>)

    @Upsert
    suspend fun upsertDetalles(detalles: List<PagoMultaDetalleEntity>)

    /**
     * Copia de los abonos en aplicacion_pago_multa (tabla de solo lectura del módulo
     * de eventos) para que su lógica vea qué multas tienen abonos y no las borre.
     */
    @Upsert
    suspend fun upsertEspejoAplicaciones(aplicaciones: List<AplicacionPagoMultaEntity>)

    @Query("SELECT COUNT(*) FROM pago_multa WHERE syncStatus != 'SYNCED'")
    fun observePagosPendientes(): Flow<Int>

    // Registro de pagos

    /** Multas de un comunero con lo abonado, para validar un pago dentro de la transacción. */
    @Query(
        """
        SELECT m.multa_id AS multaId, m.comunero_id AS comuneroId, p.nombres, p.apellidos,
               c.codigo_comunero AS codigoComunero, r.motivo,
               m.importe_aplicado AS importe,
               COALESCE((
                   SELECT SUM(d.importe_centavos) FROM pago_multa_detalle d WHERE d.multa_id = m.multa_id
               ), 0) AS abonadoCentavos,
               m.fecha_emision AS fechaEmision, m.asistencia_id AS asistenciaId, m.syncStatus
        FROM multa m
        JOIN comunero c ON c.comunero_id = m.comunero_id
        JOIN persona p ON p.persona_id = c.persona_id
        JOIN regla_multa r ON r.regla_id = m.regla_id
        WHERE m.comunero_id = :comuneroId
        """
    )
    suspend fun getMultasDeComunero(comuneroId: String): List<MultaRow>

    @Query("SELECT COUNT(*) FROM pago_multa WHERE movimiento_id = :movimientoId")
    suspend fun existePago(movimientoId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPago(pago: PagoMultaEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDetalles(detalles: List<PagoMultaDetalleEntity>)

    // Historial de pagos

    @Query(
        """
        SELECT p.movimiento_id AS movimientoId, p.fecha, p.concepto, p.monto_centavos AS montoCentavos,
               p.comunero_id AS comuneroId, per.nombres, per.apellidos, c.codigo_comunero AS codigoComunero,
               TRIM(pu.nombres || ' ' || pu.apellidos) AS registradoPorNombre,
               (SELECT COUNT(*) FROM pago_multa_detalle d WHERE d.movimiento_id = p.movimiento_id) AS multasCubiertas,
               p.syncStatus
        FROM pago_multa p
        LEFT JOIN comunero c ON c.comunero_id = p.comunero_id
        LEFT JOIN persona per ON per.persona_id = c.persona_id
        LEFT JOIN usuario u ON u.usuario_id = p.registrado_por
        LEFT JOIN persona pu ON pu.persona_id = u.persona_id
        ORDER BY p.fecha DESC, p.movimiento_id
        """
    )
    fun observeHistorial(): Flow<List<PagoResumenRow>>

    /** Multas cubiertas por un pago (motivo y fecha null si la multa ya no está en el dispositivo). */
    @Query(
        """
        SELECT d.multa_id AS multaId, d.importe_centavos AS importeCentavos, r.motivo, m.fecha_emision AS fechaEmision
        FROM pago_multa_detalle d
        LEFT JOIN multa m ON m.multa_id = d.multa_id
        LEFT JOIN regla_multa r ON r.regla_id = m.regla_id
        WHERE d.movimiento_id = :movimientoId
        ORDER BY m.fecha_emision, d.multa_id
        """
    )
    fun observeLineasDePago(movimientoId: String): Flow<List<LineaPagoRow>>
}
