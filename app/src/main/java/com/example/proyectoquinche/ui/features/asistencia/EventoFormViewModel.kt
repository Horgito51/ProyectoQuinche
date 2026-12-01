package com.example.proyectoquinche.ui.features.asistencia

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.TipoEvento
import com.example.proyectoquinche.domain.model.CampoEvento
import com.example.proyectoquinche.domain.model.EventoForm
import com.example.proyectoquinche.domain.model.MultasAfectadas
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.EventoRepository
import com.example.proyectoquinche.domain.repository.GuardarEventoResult
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

sealed interface EventoFormEvent {
    data object Guardado : EventoFormEvent
    data class Fallo(val mensaje: String) : EventoFormEvent
}

class EventoFormViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val eventoRepository: EventoRepository,
    authRepository: AuthRepository
) : ViewModel() {

    /** null = registro nuevo. */
    val eventoId: String? = savedStateHandle["eventoId"]
    val esEdicion: Boolean get() = eventoId != null

    // Cada campo vive en SavedStateHandle: sobrevive a rotación y a la muerte del proceso.
    /** "yyyy-MM-dd" */
    val fecha: StateFlow<String> = savedStateHandle.getStateFlow(KEY_FECHA, "")
    /** "HH:mm" */
    val hora: StateFlow<String> = savedStateHandle.getStateFlow(KEY_HORA, "")
    val tipo: StateFlow<TipoEvento?> = savedStateHandle.getStateFlow(KEY_TIPO, null)
    val descripcion: StateFlow<String> = savedStateHandle.getStateFlow(KEY_DESCRIPCION, "")

    val puedeEditar: StateFlow<Boolean> = authRepository.session
        .map { it?.role?.puedeEditar(AppModule.ASISTENCIAS) == true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.session.value?.role?.puedeEditar(AppModule.ASISTENCIAS) == true)

    private val _errores = MutableStateFlow<Map<CampoEvento, String>>(emptyMap())
    val errores: StateFlow<Map<CampoEvento, String>> = _errores.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    /** Multas que se recalcularán; si no es null se pide confirmación antes de guardar. */
    private val _avisoMultas = MutableStateFlow<MultasAfectadas?>(null)
    val avisoMultas: StateFlow<MultasAfectadas?> = _avisoMultas.asStateFlow()

    private val _events = Channel<EventoFormEvent>(Channel.BUFFERED)
    val events: Flow<EventoFormEvent> = _events.receiveAsFlow()

    init {
        if (savedStateHandle.get<Boolean>(KEY_CARGADO) != true) cargarInicial()
    }

    private fun cargarInicial() = viewModelScope.launch {
        val id = eventoId
        if (id == null) {
            savedStateHandle[KEY_FECHA] = LocalDate.now().toString()
            savedStateHandle[KEY_HORA] = "%02d:00".format(LocalTime.now().hour)
        } else {
            eventoRepository.getEventoForm(id)?.let { form ->
                val fechaHora = parseFecha(form.fecha)
                savedStateHandle[KEY_FECHA] = fechaHora?.toLocalDate()?.toString().orEmpty()
                savedStateHandle[KEY_HORA] = fechaHora?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty()
                savedStateHandle[KEY_TIPO] = form.tipo
                savedStateHandle[KEY_DESCRIPCION] = form.descripcion
                savedStateHandle[KEY_FECHA_ORIGINAL] = form.fecha
                savedStateHandle[KEY_TIPO_ORIGINAL] = form.tipo
            }
        }
        savedStateHandle[KEY_CARGADO] = true
    }

    fun onFechaSelected(value: LocalDate) {
        savedStateHandle[KEY_FECHA] = value.toString()
        limpiarError(CampoEvento.FECHA)
    }

    fun onHoraSelected(hour: Int, minute: Int) {
        savedStateHandle[KEY_HORA] = "%02d:%02d".format(hour, minute)
        limpiarError(CampoEvento.FECHA)
    }

    fun onTipoSelected(value: TipoEvento) {
        savedStateHandle[KEY_TIPO] = value
        limpiarError(CampoEvento.TIPO)
    }

    fun onDescripcionChanged(value: String) {
        savedStateHandle[KEY_DESCRIPCION] = value
    }

    /**
     * Si es una edición que cambia el tipo o la fecha y el evento tiene multas
     * automáticas, primero muestra el aviso; si no, guarda directamente.
     */
    fun guardar() {
        if (_guardando.value || !puedeEditar.value) return
        val id = eventoId
        val cambiaMultas = id != null && (
            tipo.value != savedStateHandle.get<TipoEvento?>(KEY_TIPO_ORIGINAL) ||
                parseFecha(fechaIso()) != savedStateHandle.get<String>(KEY_FECHA_ORIGINAL)?.let(::parseFecha)
            )
        if (!cambiaMultas) {
            guardarConfirmado()
            return
        }
        _guardando.value = true
        viewModelScope.launch {
            val afectadas = runCatching { eventoRepository.multasAfectadasPorCambio(requireNotNull(id)) }.getOrNull()
            _guardando.value = false
            if (afectadas != null && afectadas.total > 0) _avisoMultas.value = afectadas else guardarConfirmado()
        }
    }

    fun descartarAviso() {
        _avisoMultas.value = null
    }

    fun guardarConfirmado() {
        _avisoMultas.value = null
        if (_guardando.value) return
        _guardando.value = true
        viewModelScope.launch {
            val form = EventoForm(
                eventoId = eventoId,
                fecha = fechaIso(),
                tipo = tipo.value,
                descripcion = descripcion.value
            )
            runCatching { eventoRepository.guardarEvento(form) }
                .onSuccess { result ->
                    when (result) {
                        is GuardarEventoResult.Guardado -> {
                            _errores.value = emptyMap()
                            _events.send(EventoFormEvent.Guardado)
                        }
                        is GuardarEventoResult.Invalido -> _errores.value = result.errores
                    }
                }
                .onFailure { _events.send(EventoFormEvent.Fallo(it.message ?: it.javaClass.simpleName)) }
            _guardando.value = false
        }
    }

    private fun fechaIso(): String =
        if (fecha.value.isBlank() || hora.value.isBlank()) "" else "${fecha.value}T${hora.value}:00"

    private fun limpiarError(campo: CampoEvento) {
        if (campo in _errores.value) _errores.value = _errores.value - campo
    }

    companion object {
        private const val KEY_FECHA = "form_fecha"
        private const val KEY_HORA = "form_hora"
        private const val KEY_TIPO = "form_tipo"
        private const val KEY_DESCRIPCION = "form_descripcion"
        private const val KEY_FECHA_ORIGINAL = "form_fecha_original"
        private const val KEY_TIPO_ORIGINAL = "form_tipo_original"
        private const val KEY_CARGADO = "form_cargado"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                EventoFormViewModel(createSavedStateHandle(), container.eventoRepository, container.authRepository)
            }
        }
    }
}
