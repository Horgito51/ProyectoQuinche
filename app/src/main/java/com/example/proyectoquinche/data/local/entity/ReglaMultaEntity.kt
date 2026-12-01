package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tabla REGLA_MULTA. Se descarga del servidor; la app no la modifica.
 * Las fechas son ISO-8601 ("yyyy-MM-dd") y se pueden comparar como texto.
 */
@Entity(tableName = "regla_multa")
data class ReglaMultaEntity(
    @PrimaryKey
    @ColumnInfo(name = "regla_id")
    val reglaId: String,
    val motivo: String,
    @ColumnInfo(name = "valor_referencial")
    val valorReferencial: Double,
    @ColumnInfo(name = "vigente_desde")
    val vigenteDesde: String,
    @ColumnInfo(name = "vigente_hasta")
    val vigenteHasta: String? = null
)
