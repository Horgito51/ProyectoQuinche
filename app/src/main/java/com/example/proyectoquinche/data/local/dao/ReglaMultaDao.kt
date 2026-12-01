package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.ReglaMultaEntity

@Dao
interface ReglaMultaDao {

    @Query("SELECT * FROM regla_multa ORDER BY motivo COLLATE NOCASE, vigente_desde")
    suspend fun getAll(): List<ReglaMultaEntity>

    /** Regla de [motivo] vigente en [fecha] ("yyyy-MM-dd"). */
    @Query(
        """
        SELECT * FROM regla_multa
        WHERE motivo = :motivo AND vigente_desde <= :fecha
              AND (vigente_hasta IS NULL OR vigente_hasta >= :fecha)
        ORDER BY vigente_desde DESC
        LIMIT 1
        """
    )
    suspend fun getVigente(motivo: String, fecha: String): ReglaMultaEntity?

    @Upsert
    suspend fun upsertAll(reglas: List<ReglaMultaEntity>)
}
