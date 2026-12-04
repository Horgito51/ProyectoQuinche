package com.example.proyectoquinche.data.repository

import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.data.local.relation.MultaDetalleRow
import com.example.proyectoquinche.data.local.relation.MultaRow
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.model.OrigenMulta
import com.example.proyectoquinche.domain.model.ReglaOpcion
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.GuardarMultaResult
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.domain.usecase.ResultadoValidacionMulta
import com.example.proyectoquinche.domain.usecase.ValidarMultaUseCase
import com.example.proyectoquinche.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class MultaRepositoryImpl(
    db: AppDatabase,
    private val syncManager: SyncManager,
    private val authRepository: AuthRepository,
    private val validar: ValidarMultaUseCase = ValidarMultaUseCase(),
    private val nuevoId: () -> String = { UUID.randomUUID().toString() }
) : MultaRepository {

    private val dao = db.multasPagosDao()
    private val reglaMultaDao = db.reglaMultaDao()

    override fun observeMultas(): Flow<List<MultaResumen>> =
        dao.observeMultas().map { filas -> filas.map { it.toResumen() } }

    override fun observeMulta(multaId: String): Flow<MultaDetalle?> =
        dao.observeDetalle(multaId).map { it?.toDetalle() }

    override suspend fun reglasParaManual(): List<ReglaOpcion> =
        reglaMultaDao.getAll()
            .map { ReglaOpcion(it.reglaId, it.motivo, Dinero.aCentavos(it.valorReferencial), it.vigenteDesde, it.vigenteHasta) }
            .filterNot { it.esAutomatica }

    override suspend fun guardarManual(form: MultaForm): GuardarMultaResult {
        if (authRepository.session.value?.role?.puedeEditar(AppModule.MULTAS) != true) {
            return GuardarMultaResult.NoPermitido("Su rol no permite registrar multas.")
        }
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

    private fun MultaRow.toResumen() = MultaResumen(
        multaId = multaId,
        comuneroId = comuneroId,
        nombres = nombres,
        apellidos = apellidos,
        codigoComunero = codigoComunero,
        motivo = motivo,
        importe = Dinero.aCentavos(importe),
        abonado = Dinero.aCentavos(abonado),
        fechaEmision = fechaEmision,
        esManual = asistenciaId == null,
        syncStatus = syncStatus
    )

    private fun MultaDetalleRow.toDetalle() = MultaDetalle(
        multaId = multaId,
        comuneroId = comuneroId,
        nombres = nombres,
        apellidos = apellidos,
        codigoComunero = codigoComunero,
        motivo = motivo,
        valorReferencial = Dinero.aCentavos(valorReferencial),
        importe = Dinero.aCentavos(importe),
        abonado = Dinero.aCentavos(abonado),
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
        syncStatus = syncStatus
    )
}
