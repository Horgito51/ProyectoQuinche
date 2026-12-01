package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

/**
 * Tabla APLICACION_PAGO_MULTA (PK compuesta movimiento_id + multa_id).
 * Copia de solo lectura descargada del servidor: el módulo de eventos la usa
 * únicamente para saber si una multa tiene abonos. Sin claves foráneas locales
 * para que las multas sincronizadas se puedan reemplazar en cada descarga.
 */
@Entity(
    tableName = "aplicacion_pago_multa",
    primaryKeys = ["movimiento_id", "multa_id"],
    indices = [Index(value = ["multa_id"])]
)
data class AplicacionPagoMultaEntity(
    @ColumnInfo(name = "movimiento_id")
    val movimientoId: String,
    @ColumnInfo(name = "multa_id")
    val multaId: String,
    @ColumnInfo(name = "importe_aplicado")
    val importeAplicado: Double
)
