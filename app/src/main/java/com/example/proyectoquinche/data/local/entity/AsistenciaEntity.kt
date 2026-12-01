package com.example.proyectoquinche.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Syncable

/**
 * Tabla ASISTENCIA. [estado] es un valor de
 * [com.example.proyectoquinche.domain.enums.EstadoAsistencia].
 * El índice único (evento_id, comunero_id) existe solo en el dispositivo.
 */
@Entity(
    tableName = "asistencia",
    foreignKeys = [
        ForeignKey(
            entity = EventoEntity::class,
            parentColumns = ["evento_id"],
            childColumns = ["evento_id"]
        ),
        ForeignKey(
            entity = ComuneroEntity::class,
            parentColumns = ["comunero_id"],
            childColumns = ["comunero_id"]
        ),
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["usuario_id"],
            childColumns = ["registrado_por"]
        )
    ],
    indices = [
        Index(value = ["evento_id", "comunero_id"], unique = true),
        Index(value = ["comunero_id"]),
        Index(value = ["registrado_por"])
    ]
)
data class AsistenciaEntity(
    @PrimaryKey
    @ColumnInfo(name = "asistencia_id")
    val asistenciaId: String,
    @ColumnInfo(name = "evento_id")
    val eventoId: String,
    @ColumnInfo(name = "comunero_id")
    val comuneroId: String,
    val estado: String,
    @ColumnInfo(name = "registrado_por")
    val registradoPor: String,
    override val syncStatus: SyncStatus = SyncStatus.PENDING,
    override val updatedAt: Long = System.currentTimeMillis(),
    override val remoteId: String? = null
) : Syncable
