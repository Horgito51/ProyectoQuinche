package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

/**
 * Cuánto de un pago se aplicó a cada multa: copia local de APLICACION_PAGO_MULTA
 * que administra el módulo de multas y pagos (la tabla aplicacion_pago_multa de
 * Room es la copia de solo lectura del módulo de eventos y se reemplaza en cada
 * descarga). Se sincroniza junto con su [PagoMultaEntity]. Sin claves foráneas
 * locales: el pull de eventos borra y reinserta multas.
 */
@Entity(
    tableName = "pago_multa_detalle",
    primaryKeys = ["movimiento_id", "multa_id"],
    indices = [Index(value = ["multa_id"])]
)
data class PagoMultaDetalleEntity(
    @ColumnInfo(name = "movimiento_id")
    val movimientoId: String,
    @ColumnInfo(name = "multa_id")
    val multaId: String,
    @ColumnInfo(name = "importe_centavos")
    val importeCentavos: Long
)
