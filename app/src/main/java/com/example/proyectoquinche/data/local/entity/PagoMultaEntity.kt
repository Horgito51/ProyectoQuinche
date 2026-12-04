package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Syncable

/**
 * Pago de multas: copia local de las filas de MOVIMIENTO con
 * tipo_movimiento_id = 4 ("Multa pagada"). Es del módulo de multas y pagos; no
 * usa la MovimientoEntity del módulo de caja. Al subir, el mapper agrega el tipo.
 * [montoCentavos] evita los errores de Double; [fecha] es ISO-8601 sin zona.
 */
@Entity(
    tableName = "pago_multa",
    indices = [Index(value = ["comunero_id"]), Index(value = ["fecha"])]
)
data class PagoMultaEntity(
    @PrimaryKey
    @ColumnInfo(name = "movimiento_id")
    val movimientoId: String,
    @ColumnInfo(name = "comunero_id")
    val comuneroId: String?,
    @ColumnInfo(name = "registrado_por")
    val registradoPor: String,
    val fecha: String,
    @ColumnInfo(name = "monto_centavos")
    val montoCentavos: Long,
    val concepto: String,
    override val syncStatus: SyncStatus = SyncStatus.PENDING,
    override val updatedAt: Long = System.currentTimeMillis(),
    override val remoteId: String? = null
) : Syncable
