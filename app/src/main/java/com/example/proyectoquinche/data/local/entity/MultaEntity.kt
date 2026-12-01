package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Syncable

/**
 * Tabla MULTA. No tiene estado de pago: lo pagado se obtiene sumando
 * aplicacion_pago_multa.importe_aplicado. [fechaEmision] es ISO-8601 ("yyyy-MM-dd").
 */
@Entity(
    tableName = "multa",
    foreignKeys = [
        ForeignKey(
            entity = ComuneroEntity::class,
            parentColumns = ["comunero_id"],
            childColumns = ["comunero_id"]
        ),
        ForeignKey(
            entity = ReglaMultaEntity::class,
            parentColumns = ["regla_id"],
            childColumns = ["regla_id"]
        ),
        ForeignKey(
            entity = AsistenciaEntity::class,
            parentColumns = ["asistencia_id"],
            childColumns = ["asistencia_id"]
        )
    ],
    indices = [
        Index(value = ["comunero_id"]),
        Index(value = ["regla_id"]),
        Index(value = ["asistencia_id"])
    ]
)
data class MultaEntity(
    @PrimaryKey
    @ColumnInfo(name = "multa_id")
    val multaId: String,
    @ColumnInfo(name = "comunero_id")
    val comuneroId: String,
    @ColumnInfo(name = "regla_id")
    val reglaId: String,
    @ColumnInfo(name = "asistencia_id")
    val asistenciaId: String? = null,
    @ColumnInfo(name = "importe_aplicado")
    val importeAplicado: Double,
    @ColumnInfo(name = "fecha_emision")
    val fechaEmision: String,
    override val syncStatus: SyncStatus = SyncStatus.PENDING,
    override val updatedAt: Long = System.currentTimeMillis(),
    override val remoteId: String? = null
) : Syncable
