package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Syncable

/**
 * Tabla ANULACION_MULTA (adicional al diagrama, script 03_anulacion_multa.sql).
 * Cancela una multa sin borrarla. En multas automáticas guarda también la falta
 * (asistencia_id + es_inasistencia) para que la cancelación sobreviva a la
 * regeneración de la multa por el módulo de eventos. Sin claves foráneas locales:
 * el pull de eventos borra y reinserta multas. [fecha] es ISO-8601 sin zona.
 */
@Entity(
    tableName = "anulacion_multa",
    indices = [
        Index(value = ["multa_id"], unique = true),
        Index(value = ["asistencia_id", "es_inasistencia"], unique = true)
    ]
)
data class AnulacionMultaEntity(
    @PrimaryKey
    @ColumnInfo(name = "anulacion_id")
    val anulacionId: String,
    @ColumnInfo(name = "multa_id")
    val multaId: String?,
    @ColumnInfo(name = "asistencia_id")
    val asistenciaId: String?,
    @ColumnInfo(name = "es_inasistencia")
    val esInasistencia: Boolean?,
    val motivo: String,
    val fecha: String,
    @ColumnInfo(name = "registrado_por")
    val registradoPor: String,
    /** Solo local (no se sincroniza): la tesorera ocultó el aviso de "Cancelaciones por revisar". */
    @ColumnInfo(name = "revision_descartada")
    val revisionDescartada: Boolean = false,
    override val syncStatus: SyncStatus = SyncStatus.PENDING,
    override val updatedAt: Long = System.currentTimeMillis(),
    override val remoteId: String? = null
) : Syncable
