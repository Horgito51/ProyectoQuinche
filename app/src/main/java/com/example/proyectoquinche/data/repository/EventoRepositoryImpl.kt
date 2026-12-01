package com.example.proyectoquinche.data.repository

import androidx.room.withTransaction
import com.example.proyectoquinche.data.local.database.AppDatabase
import com.example.proyectoquinche.data.local.entity.AsistenciaEntity
import com.example.proyectoquinche.data.local.entity.EventoEntity
import com.example.proyectoquinche.data.local.entity.MultaEntity
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.AsistenciaFila
import com.example.proyectoquinche.domain.model.CampoEvento
import com.example.proyectoquinche.domain.model.DetalleAsistencia
import com.example.proyectoquinche.domain.model.EventoForm
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.domain.model.MultasAfectadas
import com.example.proyectoquinche.domain.model.PlanMultas
import com.example.proyectoquinche.domain.model.ReglaParaMulta
import com.example.proyectoquinche.domain.repository.EventoRepository
import com.example.proyectoquinche.domain.repository.GuardarEventoResult
import com.example.proyectoquinche.domain.repository.JustificarResult
import com.example.proyectoquinche.domain.usecase.GenerarMultasUseCase
import com.example.proyectoquinche.domain.usecase.MotivoMultaAutomatica
import com.example.proyectoquinche.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

class EventoRepositoryImpl(
    private val db: AppDatabase,
    private val syncManager: SyncManager,
    private val generarMultas: GenerarMultasUseCase
) : EventoRepository {

    private val eventoDao = db.eventoDao()
    private val asistenciaDao = db.asistenciaDao()
    private val multaDao = db.multaDao()
    private val reglaMultaDao = db.reglaMultaDao()

    override fun observeEventos(): Flow<List<EventoResumen>> = eventoDao.observeResumenes()

    override fun observeEvento(eventoId: String): Flow<EventoResumen?> = eventoDao.observeResumen(eventoId)

    override suspend fun getEventoForm(eventoId: String): EventoForm? =
        eventoDao.getById(eventoId)?.let {
            EventoForm(it.eventoId, it.fecha, TipoEvento.from(it.tipo), it.descripcion.orEmpty())
        }

    override suspend fun guardarEvento(form: EventoForm): GuardarEventoResult {
        val errores = mutableMapOf<CampoEvento, String>()
        val fecha = normalizarFecha(form.fecha)
        when {
            form.fecha.isBlank() -> errores[CampoEvento.FECHA] = "Ingrese la fecha y hora del evento"
            fecha == null -> errores[CampoEvento.FECHA] = "La fecha y hora no son válidas"
        }
        if (form.tipo == null) errores[CampoEvento.TIPO] = "Seleccione el tipo de evento"
        if (errores.isNotEmpty()) return GuardarEventoResult.Invalido(errores)

        val tipo = requireNotNull(form.tipo).name
        val descripcion = form.descripcion.trim().replace(ESPACIOS, " ").ifEmpty { null }
        val ahora = System.currentTimeMillis()

        val eventoId = db.withTransaction {
            val existente = form.eventoId?.let { eventoDao.getById(it) }
            if (existente == null) {
                val nuevoId = UUID.randomUUID().toString()
                eventoDao.insert(EventoEntity(nuevoId, requireNotNull(fecha), tipo, descripcion, updatedAt = ahora))
                nuevoId
            } else {
                val editado = existente.copy(fecha = requireNotNull(fecha), tipo = tipo, descripcion = descripcion)
                if (editado != existente) {
                    eventoDao.update(editado.copy(syncStatus = SyncStatus.PENDING, updatedAt = ahora))
                }
                if (editado.tipo != existente.tipo || editado.fecha != existente.fecha) {
                    aplicarMultas(existente.eventoId, recalcularEvento = true, ahora = ahora)
                }
                existente.eventoId
            }
        }

        syncManager.requestSync()
        return GuardarEventoResult.Guardado(eventoId)
    }

    override suspend fun multasAfectadasPorCambio(eventoId: String): MultasAfectadas =
        generarMultas.multasAfectadas(
            eventoId = eventoId,
            asistencias = asistenciaDao.getParaMultas(eventoId),
            multas = multaDao.getParaRevisar(eventoId),
            reglas = reglasParaMulta()
        )

    override fun observeControlAsistencia(eventoId: String): Flow<List<AsistenciaFila>> =
        asistenciaDao.observeControl(eventoId)

    override suspend fun guardarAsistencia(
        eventoId: String,
        estados: Map<String, EstadoAsistencia>,
        registradoPor: String
    ): PlanMultas {
        val ahora = System.currentTimeMillis()
        val plan = db.withTransaction {
            requireNotNull(eventoDao.getById(eventoId)) { "El evento $eventoId no existe" }
            val actuales = asistenciaDao.getByEvento(eventoId).associateBy { it.comuneroId }
            for ((comuneroId, estado) in estados) {
                val actual = actuales[comuneroId]
                if (actual == null) {
                    asistenciaDao.insert(
                        AsistenciaEntity(
                            asistenciaId = UUID.randomUUID().toString(),
                            eventoId = eventoId,
                            comuneroId = comuneroId,
                            estado = estado.name,
                            registradoPor = registradoPor,
                            updatedAt = ahora
                        )
                    )
                } else if (actual.estado != estado.name) {
                    asistenciaDao.update(
                        actual.copy(
                            estado = estado.name,
                            registradoPor = registradoPor,
                            syncStatus = SyncStatus.PENDING,
                            updatedAt = ahora
                        )
                    )
                }
            }
            aplicarMultas(eventoId, recalcularEvento = false, ahora = ahora)
        }
        syncManager.requestSync()
        return plan
    }

    override suspend fun detalleAsistencia(asistenciaId: String): DetalleAsistencia? {
        val fila = asistenciaDao.getDetalle(asistenciaId) ?: return null
        return DetalleAsistencia(
            asistenciaId = fila.asistenciaId,
            eventoId = fila.eventoId,
            comuneroId = fila.comuneroId,
            nombres = fila.nombres,
            apellidos = fila.apellidos,
            codigoComunero = fila.codigoComunero,
            estado = fila.estado,
            multas = multaDao.getDeAsistencia(asistenciaId)
        )
    }

    override suspend fun justificar(asistenciaId: String, registradoPor: String): JustificarResult {
        val ahora = System.currentTimeMillis()
        val resultado = db.withTransaction {
            val asistencia = asistenciaDao.getById(asistenciaId)
                ?: return@withTransaction JustificarResult.NoPermitido("La asistencia ya no existe en este dispositivo.")
            val estado = EstadoAsistencia.from(asistencia.estado)
            if (estado != EstadoAsistencia.FALTA && estado != EstadoAsistencia.ATRASO) {
                return@withTransaction JustificarResult.NoPermitido("Solo se pueden justificar faltas y atrasos.")
            }
            val conAbonos = multaDao.getDeAsistencia(asistenciaId)
                .any { MotivoMultaAutomatica.from(it.motivo) != null && it.tieneAbonos }
            if (conAbonos) {
                return@withTransaction JustificarResult.NoPermitido(
                    "La multa ya tiene abonos registrados. Para justificarla, la tesorería debe revisar primero esos pagos."
                )
            }
            val multasPrevias = multaDao.getByAsistencia(asistenciaId).map { it.multaId }.toSet()
            asistenciaDao.update(
                asistencia.copy(
                    estado = EstadoAsistencia.JUSTIFICADO.name,
                    registradoPor = registradoPor,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = ahora
                )
            )
            val plan = aplicarMultas(asistencia.eventoId, recalcularEvento = false, ahora = ahora)
            JustificarResult.Justificado(multasEliminadas = plan.borrar.count { it in multasPrevias })
        }
        if (resultado is JustificarResult.Justificado) syncManager.requestSync()
        return resultado
    }

    /** Debe llamarse dentro de una transacción. */
    private suspend fun aplicarMultas(eventoId: String, recalcularEvento: Boolean, ahora: Long): PlanMultas {
        val plan = generarMultas(
            eventoId = eventoId,
            asistencias = asistenciaDao.getParaMultas(eventoId),
            multas = multaDao.getParaRevisar(eventoId),
            reglas = reglasParaMulta(),
            recalcularEvento = recalcularEvento
        )
        if (plan.borrar.isNotEmpty()) {
            asistenciaDao.marcarPendientes(multaDao.getAsistenciaIds(plan.borrar), ahora)
            multaDao.deleteByIds(plan.borrar)
        }
        if (plan.crear.isNotEmpty()) {
            multaDao.insertAll(
                plan.crear.map {
                    MultaEntity(
                        multaId = it.multaId,
                        comuneroId = it.comuneroId,
                        reglaId = it.reglaId,
                        asistenciaId = it.asistenciaId,
                        importeAplicado = it.importeAplicado,
                        fechaEmision = it.fechaEmision,
                        updatedAt = ahora
                    )
                }
            )
        }
        return plan
    }

    private suspend fun reglasParaMulta(): List<ReglaParaMulta> =
        reglaMultaDao.getAll().map {
            ReglaParaMulta(it.reglaId, it.motivo, it.valorReferencial, it.vigenteDesde, it.vigenteHasta)
        }

    /** Lleva la fecha al formato ISO que usa el servidor ("yyyy-MM-ddTHH:mm:ss"). */
    private fun normalizarFecha(valor: String): String? = try {
        LocalDateTime.parse(valor.trim()).format(FORMATO_FECHA)
    } catch (e: DateTimeParseException) {
        null
    }

    private companion object {
        val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
        val ESPACIOS = Regex("\\s+")
    }
}
