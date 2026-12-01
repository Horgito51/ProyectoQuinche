package com.example.proyectoquinche.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.proyectoquinche.data.local.entity.AplicacionPagoMultaEntity

@Dao
interface AplicacionPagoMultaDao {

    @Query("SELECT EXISTS(SELECT 1 FROM aplicacion_pago_multa WHERE multa_id = :multaId AND importe_aplicado > 0)")
    suspend fun tieneAbonos(multaId: String): Boolean

    @Query("SELECT DISTINCT multa_id FROM aplicacion_pago_multa WHERE importe_aplicado > 0")
    suspend fun getMultasConAbonos(): List<String>

    @Upsert
    suspend fun upsertAll(aplicaciones: List<AplicacionPagoMultaEntity>)

    /** La tabla es una copia del servidor: se reemplaza completa en cada descarga. */
    @Query("DELETE FROM aplicacion_pago_multa")
    suspend fun deleteAll()
}
