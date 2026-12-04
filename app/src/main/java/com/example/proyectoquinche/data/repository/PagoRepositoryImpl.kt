package com.example.proyectoquinche.data.repository

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaDetalleEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaEntity
import com.example.proyectoquinche.data.local.relation.MultaRow
import com.example.proyectoquinche.data.local.relation.PagoResumenRow
import com.example.proyectoquinche.data.remote.mapper.toEspejo
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.DeudaParaPago
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.LineaPago
import com.example.proyectoquinche.domain.model.MultaPorCobrar
import com.example.proyectoquinche.domain.model.PagoDetalle
import com.example.proyectoquinche.domain.model.PagoResumen
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.domain.repository.PagoRepository
import com.example.proyectoquinche.domain.repository.RegistrarPagoResult
import com.example.proyectoquinche.domain.usecase.AnulacionRef
import com.example.proyectoquinche.domain.usecase.ConceptoPagoUseCase
import com.example.proyectoquinche.domain.usecase.DistribuirPagoUseCase
import com.example.proyectoquinche.domain.usecase.EstaCanceladaUseCase
import com.example.proyectoquinche.domain.usecase.MultaEnPago
import com.example.proyectoquinche.domain.usecase.MultaRef
import com.example.proyectoquinche.domain.usecase.ResultadoValidacionPago
import com.example.proyectoquinche.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class PagoRepositoryImpl(
    private val db: AppDatabase,
    private val syncManager: SyncManager,
    private val authRepository: AuthRepository,
    private val multaRepository: MultaRepository,
    private val distribuir: DistribuirPagoUseCase = DistribuirPagoUseCase(),
    private val concepto: ConceptoPagoUseCase = ConceptoPagoUseCase(),
    private val estaCancelada: EstaCanceladaUseCase = EstaCanceladaUseCase()
) : PagoRepository {

    private val dao = db.multasPagosDao()

    override fun observeHistorial(): Flow<List<PagoResumen>> =
        dao.observeHistorial().map { filas -> filas.map { it.toResumen() } }

    override fun observePagosPendientes(): Flow<List<PagoResumen>> =
        observeHistorial().map { pagos -> pagos.filter { it.pendiente } }

    override fun observePago(movimientoId: String): Flow<PagoDetalle?> =
        combine(observeHistorial(), dao.observeLineasDePago(movimientoId), multaRepository.observeMultas()) { pagos, lineas, multas ->
            val pago = pagos.firstOrNull { it.movimientoId == movimientoId } ?: return@combine null
            val estados = multas.associate { it.multaId to it.estado }
            PagoDetalle(
                pago = pago,
                lineas = lineas.map {
                    LineaPago(it.multaId, it.motivo, it.fechaEmision, it.importeCentavos, estados[it.multaId])
                }
            )
        }

    override fun observeDeuda(comuneroId: String): Flow<DeudaParaPago?> =
        multaRepository.observeMultas().map { todas ->
            val delComunero = todas.filter { it.comuneroId == comuneroId }
            val primera = delComunero.firstOrNull() ?: return@map null
            DeudaParaPago(
                comuneroId = comuneroId,
                nombres = primera.nombres,
                apellidos = primera.apellidos,
                codigoComunero = primera.codigoComunero,
                multas = delComunero
                    .filter { it.saldo > 0 }
                    .map { MultaPorCobrar(it.multaId, it.motivo, it.fechaEmision, it.importe, it.abonado) }
                    .sortedWith(compareBy<MultaPorCobrar> { it.fechaEmision }.thenBy { it.multaId })
            )
        }

    override suspend fun registrar(
        movimientoId: String,
        comuneroId: String,
        montoTexto: String,
        importes: Map<String, String>
    ): RegistrarPagoResult {
        val usuario = authRepository.session.value?.takeIf { it.role.puedeEditar(AppModule.MULTAS) }
            ?: return RegistrarPagoResult.NoPermitido("Su rol no permite registrar pagos.")
        val ahora = System.currentTimeMillis()

        val resultado = db.withTransaction {
            if (dao.existePago(movimientoId) > 0) return@withTransaction RegistrarPagoResult.YaRegistrado

            // Saldos actuales (pudieron cambiar mientras el formulario estaba abierto).
            val multas = multasPorCobrar(dao.getMultasDeComunero(comuneroId), dao.getAnulaciones())
            val pago = when (val validacion = distribuir.validar(montoTexto, importes, multas)) {
                is ResultadoValidacionPago.Invalido -> return@withTransaction RegistrarPagoResult.Invalido(validacion.errores)
                is ResultadoValidacionPago.Valido -> validacion.pago
            }
            val porId = multas.associateBy { it.multaId }
            val detalles = pago.aplicaciones.map { PagoMultaDetalleEntity(movimientoId, it.multaId, it.importe) }

            dao.insertPago(
                PagoMultaEntity(
                    movimientoId = movimientoId,
                    comuneroId = comuneroId,
                    registradoPor = usuario.usuarioId,
                    fecha = LocalDateTime.now().format(FORMATO_FECHA),
                    montoCentavos = pago.monto,
                    concepto = concepto(pago.aplicaciones.map { MultaEnPago(porId.getValue(it.multaId).fechaEmision, it.cubreSaldo) }),
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = ahora
                )
            )
            dao.insertDetalles(detalles)
            // Para que el módulo de eventos vea de inmediato que estas multas tienen abonos.
            dao.upsertEspejoAplicaciones(detalles.map { it.toEspejo() })
            RegistrarPagoResult.Registrado
        }
        if (resultado is RegistrarPagoResult.Registrado) syncManager.requestSync()
        return resultado
    }

    private fun PagoResumenRow.toResumen() = PagoResumen(
        movimientoId = movimientoId,
        fecha = fecha,
        concepto = concepto,
        monto = montoCentavos,
        comuneroId = comuneroId,
        nombres = nombres,
        apellidos = apellidos,
        codigoComunero = codigoComunero,
        registradoPorNombre = registradoPorNombre,
        multasCubiertas = multasCubiertas,
        syncStatus = syncStatus
    )

    /** Multas vigentes (no canceladas) con saldo, a partir de las filas de Room. */
    private fun multasPorCobrar(filas: List<MultaRow>, anulaciones: List<AnulacionMultaEntity>): List<MultaPorCobrar> {
        val canceladas = estaCancelada(
            filas.map { MultaRef(it.multaId, it.asistenciaId, it.motivo) },
            anulaciones.map { AnulacionRef(it.anulacionId, it.multaId, it.asistenciaId, it.esInasistencia) }
        ).keys
        return filas
            .filter { it.multaId !in canceladas }
            .map { MultaPorCobrar(it.multaId, it.motivo, it.fechaEmision, Dinero.aCentavos(it.importe), it.abonadoCentavos) }
            .filter { it.saldo > 0 }
    }

    private companion object {
        val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    }
}
