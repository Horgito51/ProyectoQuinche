package com.example.proyectoquinche.data.repository

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.relation.MultaDetalleRow
import com.example.proyectoquinche.data.local.relation.MultaRow
import com.example.proyectoquinche.data.local.relation.PagoAplicadoRow
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.Cancelacion
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.model.OrigenMulta
import com.example.proyectoquinche.domain.model.PagoAplicado
import com.example.proyectoquinche.domain.model.ReglaOpcion
import com.example.proyectoquinche.domain.model.ResumenDeuda
import com.example.proyectoquinche.domain.model.RevisionCancelacion
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.CancelarMultaResult
import com.example.proyectoquinche.domain.repository.GuardarMultaResult
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.domain.usecase.AnulacionRef
import com.example.proyectoquinche.domain.usecase.CalcularSaldosUseCase
import com.example.proyectoquinche.domain.usecase.EstaCanceladaUseCase
import com.example.proyectoquinche.domain.usecase.MultaRef
import com.example.proyectoquinche.domain.usecase.ResultadoValidacionMulta
import com.example.proyectoquinche.domain.usecase.ValidarMultaUseCase
import com.example.proyectoquinche.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

class MultaRepositoryImpl(
    private val db: AppDatabase,
    private val syncManager: SyncManager,
    private val authRepository: AuthRepository,
    private val validar: ValidarMultaUseCase = ValidarMultaUseCase(),
    private val estaCancelada: EstaCanceladaUseCase = EstaCanceladaUseCase(),
    private val calcularSaldos: CalcularSaldosUseCase = CalcularSaldosUseCase(),
    private val nuevoId: () -> String = { UUID.randomUUID().toString() }
) : MultaRepository {

    private val dao = db.multasPagosDao()
    private val reglaMultaDao = db.reglaMultaDao()

    override fun observeMultas(): Flow<List<MultaResumen>> =
        combine(dao.observeMultas(), dao.observeAnulaciones()) { filas, anulaciones ->
            val canceladas = estaCancelada(filas.map { it.ref() }, anulaciones.map { it.ref() })
            val porId = anulaciones.associateBy { it.anulacionId }
            filas.map { fila ->
                fila.toResumen(canceladas[fila.multaId]?.let { porId[it] }?.toCancelacion())
            }
        }

    override fun observeMulta(multaId: String): Flow<MultaDetalle?> =
        combine(dao.observeDetalle(multaId), observeMultas(), dao.observePagosDeMulta(multaId)) { fila, multas, pagos ->
            fila ?: return@combine null
            val cancelacion = multas.firstOrNull { it.multaId == multaId }?.cancelacion
                ?.let { it.copy(registradoPorNombre = dao.getNombreUsuario(it.registradoPor)) }
            fila.toDetalle(cancelacion, calcularSaldos.deudaDe(fila.comuneroId, multas))
                .copy(pagos = pagos.map { it.toPagoAplicado() })
        }

    override fun observeResumenDeuda(): Flow<ResumenDeuda> = observeMultas().map { calcularSaldos(it) }

    override fun observeRevisiones(): Flow<List<RevisionCancelacion>> =
        combine(dao.observeAnulacionesConAsistencia(), dao.observeAnulaciones(), observeMultas()) { filas, anulaciones, multas ->
            val huerfanas = estaCancelada
                .huerfanas(multas.map { MultaRef(it.multaId, it.asistenciaId, it.motivo) }, anulaciones.map { it.ref() })
                .map { it.anulacionId }
                .toSet()
            val porId = anulaciones.associateBy { it.anulacionId }
            filas.mapNotNull { fila ->
                val anulacion = porId[fila.anulacionId] ?: return@mapNotNull null
                // Solo atraso reiterado: una inasistencia sin multa ya no corresponde (justificada o asiste).
                if (fila.anulacionId !in huerfanas || anulacion.esInasistencia != false || anulacion.revisionDescartada) {
                    return@mapNotNull null
                }
                val candidatas = multas.filter {
                    it.comuneroId == fila.comuneroId && !it.cancelada && it.abonado <= 0 &&
                        it.asistenciaId != null && estaCancelada.categoria(it.motivo) == false
                }
                if (candidatas.isEmpty()) return@mapNotNull null
                RevisionCancelacion(
                    anulacionId = anulacion.anulacionId,
                    comuneroId = fila.comuneroId,
                    nombres = fila.nombres,
                    apellidos = fila.apellidos,
                    motivo = anulacion.motivo,
                    fecha = anulacion.fecha,
                    eventoFecha = fila.eventoFecha,
                    eventoTipo = fila.eventoTipo,
                    candidatas = candidatas
                )
            }
        }

    override suspend fun reglasParaManual(): List<ReglaOpcion> =
        reglaMultaDao.getAll()
            .map { ReglaOpcion(it.reglaId, it.motivo, Dinero.aCentavos(it.valorReferencial), it.vigenteDesde, it.vigenteHasta) }
            .filterNot { it.esAutomatica }

    override suspend fun guardarManual(form: MultaForm): GuardarMultaResult {
        if (!puedeEditar()) return GuardarMultaResult.NoPermitido("Su rol no permite registrar multas.")
        val resultado = validar(form, reglasParaManual(), dao.getComunerosActivosIds().toSet())
        val multa = when (resultado) {
            is ResultadoValidacionMulta.Invalida -> return GuardarMultaResult.Invalida(resultado.errores)
            is ResultadoValidacionMulta.Valida -> resultado.multa
        }
        val multaId = nuevoId()
        dao.insertMulta(
            MultaEntity(
                multaId = multaId,
                comuneroId = multa.comuneroId,
                reglaId = multa.reglaId,
                asistenciaId = null,
                importeAplicado = Dinero.aDouble(multa.importeCentavos),
                fechaEmision = multa.fechaEmision,
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
        )
        syncManager.requestSync()
        return GuardarMultaResult.Guardada(multaId)
    }

    override suspend fun cancelar(multaId: String, motivo: String): CancelarMultaResult {
        val usuarioId = usuarioQuePuedeEditar()
            ?: return CancelarMultaResult.NoPermitido("Su rol no permite cancelar multas.")
        val texto = motivo.trim().replace(ESPACIOS, " ")
        when {
            texto.isEmpty() -> return CancelarMultaResult.Invalida("Escriba el motivo de la cancelación")
            texto.length > MAX_MOTIVO -> return CancelarMultaResult.Invalida("Use máximo $MAX_MOTIVO caracteres")
        }
        val ahora = System.currentTimeMillis()
        val resultado = db.withTransaction {
            val multa = dao.getMulta(multaId)
                ?: return@withTransaction CancelarMultaResult.NoPermitido("La multa ya no existe en este dispositivo.")
            validarCancelable(multa)?.let { return@withTransaction it }
            val falta = estaCancelada.falta(multa.ref())
            dao.insertAnulacion(
                AnulacionMultaEntity(
                    anulacionId = nuevoId(),
                    multaId = multa.multaId,
                    asistenciaId = falta?.first,
                    esInasistencia = falta?.second,
                    motivo = texto,
                    fecha = LocalDateTime.now().format(FORMATO_FECHA),
                    registradoPor = usuarioId,
                    updatedAt = ahora
                )
            )
            CancelarMultaResult.Cancelada
        }
        if (resultado is CancelarMultaResult.Cancelada) syncManager.requestSync()
        return resultado
    }

    override suspend fun aplicarAnulacion(anulacionId: String, multaId: String): CancelarMultaResult {
        if (usuarioQuePuedeEditar() == null) return CancelarMultaResult.NoPermitido("Su rol no permite cancelar multas.")
        val resultado = db.withTransaction {
            val anulacion = dao.getAnulacion(anulacionId)
                ?: return@withTransaction CancelarMultaResult.NoPermitido("La cancelación ya no existe en este dispositivo.")
            val multa = dao.getMulta(multaId)
                ?: return@withTransaction CancelarMultaResult.NoPermitido("La multa ya no existe en este dispositivo.")
            validarCancelable(multa)?.let { return@withTransaction it }
            val falta = estaCancelada.falta(multa.ref())
                ?: return@withTransaction CancelarMultaResult.NoPermitido("Solo se puede aplicar a una multa automática.")
            dao.updateAnulacion(
                anulacion.copy(
                    multaId = multa.multaId,
                    asistenciaId = falta.first,
                    esInasistencia = falta.second,
                    revisionDescartada = false,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = System.currentTimeMillis()
                )
            )
            CancelarMultaResult.Cancelada
        }
        if (resultado is CancelarMultaResult.Cancelada) syncManager.requestSync()
        return resultado
    }

    override suspend fun descartarRevision(anulacionId: String) = dao.descartarRevision(anulacionId)

    /** Debe llamarse dentro de una transacción. null si la multa se puede cancelar. */
    private suspend fun validarCancelable(multa: MultaRow): CancelarMultaResult? = when {
        multa.abonadoCentavos > 0 ->
            CancelarMultaResult.NoPermitido("La multa ya tiene abonos registrados; no se puede cancelar.")
        estaCancelada(listOf(multa.ref()), dao.getAnulaciones().map { it.ref() }).isNotEmpty() ->
            CancelarMultaResult.NoPermitido("La multa ya está cancelada.")
        else -> null
    }

    private fun puedeEditar(): Boolean = authRepository.session.value?.role?.puedeEditar(AppModule.MULTAS) == true

    private fun usuarioQuePuedeEditar(): String? =
        authRepository.session.value?.takeIf { it.role.puedeEditar(AppModule.MULTAS) }?.usuarioId

    private fun MultaRow.ref() = MultaRef(multaId, asistenciaId, motivo)

    private fun AnulacionMultaEntity.ref() = AnulacionRef(anulacionId, multaId, asistenciaId, esInasistencia)

    private fun PagoAplicadoRow.toPagoAplicado() = PagoAplicado(
        movimientoId = movimientoId,
        fecha = fecha,
        concepto = concepto,
        importeAplicado = importeCentavos,
        montoTotal = montoCentavos,
        registradoPorNombre = registradoPorNombre,
        syncStatus = syncStatus
    )

    private fun AnulacionMultaEntity.toCancelacion() =
        Cancelacion(anulacionId, motivo, fecha, registradoPor, syncStatus = syncStatus)

    private fun MultaRow.toResumen(cancelacion: Cancelacion?) = MultaResumen(
        multaId = multaId,
        comuneroId = comuneroId,
        nombres = nombres,
        apellidos = apellidos,
        codigoComunero = codigoComunero,
        motivo = motivo,
        importe = Dinero.aCentavos(importe),
        abonado = abonadoCentavos,
        fechaEmision = fechaEmision,
        asistenciaId = asistenciaId,
        syncStatus = syncStatus,
        cancelacion = cancelacion
    )

    private fun MultaDetalleRow.toDetalle(cancelacion: Cancelacion?, deudaComunero: Long) = MultaDetalle(
        multaId = multaId,
        comuneroId = comuneroId,
        nombres = nombres,
        apellidos = apellidos,
        codigoComunero = codigoComunero,
        motivo = motivo,
        valorReferencial = Dinero.aCentavos(valorReferencial),
        importe = Dinero.aCentavos(importe),
        abonado = abonadoCentavos,
        fechaEmision = fechaEmision,
        origen = asistenciaId?.let {
            OrigenMulta(
                asistenciaId = it,
                estadoAsistencia = EstadoAsistencia.from(estadoAsistencia),
                eventoFecha = eventoFecha,
                eventoTipo = TipoEvento.from(eventoTipo),
                eventoDescripcion = eventoDescripcion
            )
        },
        syncStatus = syncStatus,
        cancelacion = cancelacion,
        deudaComunero = deudaComunero
    )

    private companion object {
        const val MAX_MOTIVO = 300
        val ESPACIOS = Regex("\\s+")
        val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    }
}
