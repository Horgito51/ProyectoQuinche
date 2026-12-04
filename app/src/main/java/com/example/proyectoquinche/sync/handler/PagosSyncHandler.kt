package com.example.proyectoquinche.sync.handler

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.remote.RemoteException
import com.example.proyectoquinche.data.remote.SupabaseClient
import com.example.proyectoquinche.data.remote.mapper.tipoMovimiento
import com.example.proyectoquinche.data.remote.mapper.toAnulacionMultaEntity
import com.example.proyectoquinche.data.remote.mapper.toEspejo
import com.example.proyectoquinche.data.remote.mapper.toJson
import com.example.proyectoquinche.data.remote.mapper.toPagoMultaDetalleEntity
import com.example.proyectoquinche.data.remote.mapper.toPagoMultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Caja
import com.example.proyectoquinche.sync.SyncHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Módulo de multas y pagos: sube y descarga
 * - pagos: movimiento (tipo "Multa pagada") + aplicacion_pago_multa, y
 * - anulacion_multa.
 * Debe registrarse DESPUÉS de [EventosSyncHandler]: pagos y anulaciones apuntan a
 * multas y asistencias que ese handler sube primero.
 *
 * Un fallo aquí detiene toda la sincronización (SyncManager no llega a los pull),
 * por eso los conflictos esperables se resuelven sin lanzar excepción.
 */
class PagosSyncHandler(
    private val db: AppDatabase,
    private val client: SupabaseClient
) : SyncHandler {

    private val dao = db.multasPagosDao()

    override fun observePendingCount(): Flow<Int> =
        combine(dao.observePagosPendientes(), dao.observeAnulacionesPendientes()) { pagos, anulaciones -> pagos + anulaciones }

    override suspend fun push() {
        pushPagos()
        pushAnulaciones()
    }

    /**
     * Primero el movimiento y después sus aplicaciones (la FK lo exige). Los UUID se
     * generan en el dispositivo y se usa upsert: un reintento no duplica nada.
     */
    private suspend fun pushPagos() {
        val pagos = dao.getPagosBySyncStatuses(PENDIENTES)
        if (pagos.isEmpty()) return
        val ids = pagos.map { it.movimientoId }
        try {
            val detalles = dao.getDetalles(ids)
            client.upsert(MOVIMIENTO, pagos.map { it.toJson() }, onConflict = "movimiento_id")
            client.upsert(APLICACION, detalles.map { it.toJson() }, onConflict = "movimiento_id,multa_id")
        } catch (e: Exception) {
            dao.updatePagosSyncStatus(ids, SyncStatus.ERROR)
            throw e
        }
        pagos.forEach { dao.markPagoSynced(it.movimientoId, it.updatedAt) }
    }

    private suspend fun pushAnulaciones() {
        dao.desvincularPendientesSinMulta()
        val pendientes = dao.getAnulacionesBySyncStatuses(PENDIENTES)
        if (pendientes.isEmpty()) return
        try {
            client.upsert(TABLA, pendientes.map { it.toJson() }, onConflict = "anulacion_id")
            pendientes.forEach { dao.markAnulacionSynced(it.anulacionId, it.updatedAt) }
        } catch (e: RemoteException) {
            if (!e.esDuplicado()) {
                dao.updateAnulacionesSyncStatus(pendientes.map { it.anulacionId }, SyncStatus.ERROR)
                throw e
            }
            // Otro dispositivo ya canceló alguna de estas multas: se sube una por una.
            pendientes.forEach { subirUna(it) }
        } catch (e: Exception) {
            dao.updateAnulacionesSyncStatus(pendientes.map { it.anulacionId }, SyncStatus.ERROR)
            throw e
        }
    }

    private suspend fun subirUna(anulacion: AnulacionMultaEntity) {
        try {
            client.upsert(TABLA, listOf(anulacion.toJson()), onConflict = "anulacion_id")
            dao.markAnulacionSynced(anulacion.anulacionId, anulacion.updatedAt)
        } catch (e: RemoteException) {
            if (!e.esDuplicado()) {
                dao.updateAnulacionesSyncStatus(listOf(anulacion.anulacionId), SyncStatus.ERROR)
                throw e
            }
            // La multa (o la falta) ya está cancelada en el servidor: se descarta la
            // copia local y en el pull baja la anulación que ganó.
            dao.deleteAnulacion(anulacion.anulacionId)
        }
    }

    override suspend fun pull() {
        pullPagos()
        pullAnulaciones()
    }

    /**
     * Baja los movimientos de tipo "Multa pagada" (y cualquier otro al que apunte
     * una aplicación) con sus aplicaciones. Al final vuelve a copiar en la tabla de
     * eventos los abonos aún no subidos, para que su lógica no borre esas multas.
     */
    private suspend fun pullPagos() {
        val aplicaciones = client.selectAll(APLICACION, orderBy = "movimiento_id,multa_id")
        val conAplicaciones = aplicaciones.map { it.getString("movimiento_id") }.toSet()
        val pagos = client.selectAll(MOVIMIENTO, orderBy = "movimiento_id")
            .filter { it.tipoMovimiento() == Caja.TIPO_MULTA_PAGADA || it.getString("movimiento_id") in conAplicaciones }
            .map { it.toPagoMultaEntity() }
        val detalles = aplicaciones.map { it.toPagoMultaDetalleEntity() }

        db.withTransaction {
            // Los pagos aún no subidos prevalecen sobre lo descargado.
            val pendientes = dao.getPagosBySyncStatuses(PENDIENTES).map { it.movimientoId }.toSet()
            dao.deleteDetallesSincronizados()
            dao.deletePagosSincronizados()
            dao.upsertPagos(pagos.filterNot { it.movimientoId in pendientes })
            dao.upsertDetalles(detalles.filterNot { it.movimientoId in pendientes })
            dao.upsertEspejoAplicaciones(dao.getDetallesPendientes().map { it.toEspejo() })
        }
    }

    private suspend fun pullAnulaciones() {
        val remotas = client.selectAll(TABLA, orderBy = "anulacion_id").map { it.toAnulacionMultaEntity() }
        db.withTransaction {
            // Los cambios locales aún no subidos prevalecen sobre lo descargado.
            val pendientes = dao.getAnulacionesBySyncStatuses(PENDIENTES)
            val ids = pendientes.map { it.anulacionId }.toSet()
            val multas = pendientes.mapNotNull { it.multaId }.toSet()
            val faltas = pendientes.filter { it.asistenciaId != null }.map { it.asistenciaId to it.esInasistencia }.toSet()
            val descartadas = dao.getRevisionesDescartadas().toSet()

            dao.deleteAnulacionesSynced()
            dao.upsertAnulaciones(
                remotas
                    .filterNot { remota ->
                        remota.anulacionId in ids ||
                            (remota.multaId != null && remota.multaId in multas) ||
                            (remota.asistenciaId != null && (remota.asistenciaId to remota.esInasistencia) in faltas)
                    }
                    .map { it.copy(revisionDescartada = it.anulacionId in descartadas) }
            )
        }
    }

    /** PostgREST responde 409 con código 23505 cuando se viola una restricción única. */
    private fun RemoteException.esDuplicado(): Boolean =
        httpCode == 409 && message.orEmpty().contains("23505")

    private companion object {
        const val TABLA = "anulacion_multa"
        const val MOVIMIENTO = "movimiento"
        const val APLICACION = "aplicacion_pago_multa"
        val PENDIENTES = listOf(SyncStatus.PENDING, SyncStatus.ERROR)
    }
}
