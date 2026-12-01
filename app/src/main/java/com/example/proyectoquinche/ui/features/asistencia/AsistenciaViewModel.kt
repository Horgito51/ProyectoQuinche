package com.example.proyectoquinche.ui.features.asistencia

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.EstadoAsistencia
import com.example.proyectoquinche.domain.model.AsistenciaFila
import com.example.proyectoquinche.domain.model.DetalleAsistencia
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.domain.model.PlanMultas
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.EventoRepository
import com.example.proyectoquinche.domain.repository.JustificarResult
import com.example.proyectoquinche.domain.usecase.MotivoMultaAutomatica
import com.example.proyectoquinche.ui.common.appContainer
import com.example.proyectoquinche.util.TextNormalizer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un comunero en el control, con el estado que se ve en pantalla (guardado o recién marcado). */
data class FilaControl(
    val fila: AsistenciaFila,
    val estado: EstadoAsistencia?,
    val sinGuardar: Boolean
)

data class AsistenciaUiState(
    val cargando: Boolean = true,
    val evento: EventoResumen? = null,
    val filas: List<FilaControl> = emptyList(),
    val total: Int = 0,
    val asisten: Int = 0,
    val atrasos: Int = 0,
    val faltas: Int = 0,
    val justificados: Int = 0,
    val cambiosSinGuardar: Int = 0,
    val puedeEditar: Boolean = false
) {
    val marcados: Int get() = asisten + atrasos + faltas + justificados
}

/** Detalle de una asistencia guardada y si se puede justificar. */
data class JustificacionUi(
    val detalle: DetalleAsistencia,
    /** Motivo por el que no se puede justificar; null si se puede. */
    val bloqueo: String?,
    val puedeJustificar: Boolean,
    val procesando: Boolean = false
)

class AsistenciaViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val eventoRepository: EventoRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    val eventoId: String = requireNotNull(savedStateHandle["eventoId"])

    val busqueda: StateFlow<String> = savedStateHandle.getStateFlow(KEY_BUSQUEDA, "")

    /** comunero_id → estado marcado y aún no guardado. Sobrevive a la rotación y a la muerte del proceso. */
    private val cambios: StateFlow<Map<String, String>> = savedStateHandle.getStateFlow(KEY_CAMBIOS, HashMap())

    val state: StateFlow<AsistenciaUiState> = combine(
        eventoRepository.observeEvento(eventoId),
        eventoRepository.observeControlAsistencia(eventoId),
        cambios,
        busqueda,
        authRepository.session
    ) { evento, filas, cambios, busqueda, user ->
        val control = filas.map { fila ->
            val marcado = cambios[fila.comuneroId]?.let(EstadoAsistencia::from)
            FilaControl(fila, marcado ?: fila.estadoAsistencia, sinGuardar = marcado != null)
        }
        val estados = control.groupingBy { it.estado }.eachCount()
        AsistenciaUiState(
            cargando = false,
            evento = evento,
            filas = control.filter {
                TextNormalizer.matches(busqueda, it.fila.nombreCompleto, it.fila.codigoComunero)
            },
            total = control.size,
            asisten = estados[EstadoAsistencia.ASISTE] ?: 0,
            atrasos = estados[EstadoAsistencia.ATRASO] ?: 0,
            faltas = estados[EstadoAsistencia.FALTA] ?: 0,
            justificados = estados[EstadoAsistencia.JUSTIFICADO] ?: 0,
            cambiosSinGuardar = cambios.size,
            puedeEditar = user?.role?.puedeEditar(AppModule.ASISTENCIAS) == true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AsistenciaUiState())

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _justificacion = MutableStateFlow<JustificacionUi?>(null)
    val justificacion: StateFlow<JustificacionUi?> = _justificacion.asStateFlow()

    private val _mensajes = Channel<String>(Channel.BUFFERED)
    val mensajes: Flow<String> = _mensajes.receiveAsFlow()

    fun onBusquedaChanged(value: String) {
        savedStateHandle[KEY_BUSQUEDA] = value
    }

    fun marcar(fila: AsistenciaFila, estado: EstadoAsistencia) {
        if (!state.value.puedeEditar) return
        val nuevos = HashMap(cambios.value)
        if (fila.estadoAsistencia == estado) nuevos.remove(fila.comuneroId) else nuevos[fila.comuneroId] = estado.name
        savedStateHandle[KEY_CAMBIOS] = nuevos
    }

    fun guardar() {
        if (_guardando.value || !state.value.puedeEditar) return
        val usuarioId = authRepository.session.value?.usuarioId ?: return
        val estados = cambios.value.mapNotNull { (comuneroId, estado) ->
            EstadoAsistencia.from(estado)?.let { comuneroId to it }
        }.toMap()
        if (estados.isEmpty()) {
            _mensajes.trySend("No hay cambios por guardar")
            return
        }
        _guardando.value = true
        viewModelScope.launch {
            runCatching { eventoRepository.guardarAsistencia(eventoId, estados, usuarioId) }
                .onSuccess { plan ->
                    savedStateHandle[KEY_CAMBIOS] = HashMap<String, String>()
                    _mensajes.send(resumenGuardado(plan))
                }
                .onFailure { _mensajes.send("No se pudo guardar: ${it.message ?: it.javaClass.simpleName}") }
            _guardando.value = false
        }
    }

    fun abrirDetalle(fila: AsistenciaFila) {
        val asistenciaId = fila.asistenciaId
        if (asistenciaId == null) {
            _mensajes.trySend("${fila.nombreCompleto} aún no tiene asistencia guardada en este evento")
            return
        }
        viewModelScope.launch {
            val detalle = eventoRepository.detalleAsistencia(asistenciaId) ?: return@launch
            val estado = detalle.estadoAsistencia
            val justificable = estado == EstadoAsistencia.FALTA || estado == EstadoAsistencia.ATRASO
            val abonos = detalle.multas.filter { MotivoMultaAutomatica.from(it.motivo) != null && it.tieneAbonos }
            val bloqueo = when {
                !justificable || !state.value.puedeEditar -> null
                fila.comuneroId in cambios.value -> "Guarde primero los cambios de asistencia de este comunero."
                abonos.isNotEmpty() ->
                    "La multa ya tiene abonos por ${formatoMonto(abonos.sumOf { it.abonado })}. " +
                        "Para justificarla, la tesorería debe revisar primero esos pagos."
                else -> null
            }
            _justificacion.value = JustificacionUi(
                detalle = detalle,
                bloqueo = bloqueo,
                puedeJustificar = justificable && state.value.puedeEditar && bloqueo == null
            )
        }
    }

    fun cerrarDetalle() {
        _justificacion.value = null
    }

    fun justificar() {
        val actual = _justificacion.value ?: return
        if (actual.procesando || !actual.puedeJustificar) return
        val usuarioId = authRepository.session.value?.usuarioId ?: return
        _justificacion.value = actual.copy(procesando = true)
        viewModelScope.launch {
            runCatching { eventoRepository.justificar(actual.detalle.asistenciaId, usuarioId) }
                .onSuccess { result ->
                    when (result) {
                        is JustificarResult.Justificado -> {
                            _justificacion.value = null
                            _mensajes.send(
                                when (result.multasEliminadas) {
                                    0 -> "Asistencia justificada"
                                    1 -> "Asistencia justificada · se eliminó 1 multa"
                                    else -> "Asistencia justificada · se eliminaron ${result.multasEliminadas} multas"
                                }
                            )
                        }
                        is JustificarResult.NoPermitido ->
                            _justificacion.value = actual.copy(bloqueo = result.motivo, puedeJustificar = false)
                    }
                }
                .onFailure {
                    _justificacion.value = actual
                    _mensajes.send("No se pudo justificar: ${it.message ?: it.javaClass.simpleName}")
                }
        }
    }

    private fun resumenGuardado(plan: PlanMultas): String = buildList {
        add("Asistencia guardada")
        when (plan.crear.size) {
            0 -> Unit
            1 -> add("1 multa generada")
            else -> add("${plan.crear.size} multas generadas")
        }
        when (plan.borrar.size) {
            0 -> Unit
            1 -> add("1 multa eliminada")
            else -> add("${plan.borrar.size} multas eliminadas")
        }
        if (plan.conservadasConAbonos.isNotEmpty()) {
            add("${plan.conservadasConAbonos.size} con abonos se conservaron")
        }
        if (plan.motivosSinRegla.isNotEmpty()) {
            add("sin regla vigente: ${plan.motivosSinRegla.joinToString()}")
        }
    }.joinToString(" · ")

    companion object {
        private const val KEY_BUSQUEDA = "busqueda"
        private const val KEY_CAMBIOS = "cambios"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                AsistenciaViewModel(createSavedStateHandle(), container.eventoRepository, container.authRepository)
            }
        }
    }
}
