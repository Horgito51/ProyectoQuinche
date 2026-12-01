package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Syncable

/**
 * Tabla EVENTO. La fecha se guarda tal como la entrega el servidor
 * (ISO-8601 sin zona, p. ej. "2026-10-04T10:15:00"); [tipo] es un valor de
 * [com.example.proyectoquinche.domain.enums.TipoEvento].
 */
@Entity(
    tableName = "evento",
    indices = [Index(value = ["fecha"])]
)
data class EventoEntity(
    @PrimaryKey
    @ColumnInfo(name = "evento_id")
    val eventoId: String,
    val fecha: String,
    val tipo: String,
    val descripcion: String? = null,
    override val syncStatus: SyncStatus = SyncStatus.PENDING,
    override val updatedAt: Long = System.currentTimeMillis(),
    override val remoteId: String? = null
) : Syncable
