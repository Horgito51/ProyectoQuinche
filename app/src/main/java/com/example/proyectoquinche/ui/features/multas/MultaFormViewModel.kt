package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.enums.EstadoComunero
import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.ComuneroResumen
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.ReglaOpcion
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.ComuneroRepository
import com.example.proyectoquinche.domain.repository.GuardarMultaResult
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface MultaFormEvent {
    data object Guardada : MultaFormEvent
    data class Fallo(val mensaje: String) : MultaFormEvent
}

/** Registro de una multa manual (solo roles que pueden editar MULTAS). */
class MultaFormViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val multaRepository: MultaRepository,
    comuneroRepository: ComuneroRepository,
    authRepository: AuthRepository
) : ViewModel() {

    // Cada campo vive en SavedStateHandle: sobrevive a rotación y a la muerte del proceso.
    val comuneroId: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_COMUNERO, null)
    val reglaId: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_REGLA, null)
    /** "yyyy-MM-dd" */
    val fecha: StateFlow<String> = savedStateHandle.getStateFlow(KEY_FECHA, LocalDate.now().toString())
    val importe: StateFlow<String> = savedStateHandle.getStateFlow(KEY_IMPORTE, "")

    val puedeEditar: StateFlow<Boolean> = authRepository.session
        .map { it?.role?.puedeEditar(AppModule.MULTAS) == true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.session.value?.role?.puedeEditar(AppModule.MULTAS) == true)

    /** Comuneros activos, para el buscador. */
    val comuneros: StateFlow<List<ComuneroResumen>> = comuneroRepository.observeComuneros()
        .map { lista -> lista.filter { it.estado == EstadoComunero.ACTIVO } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val reglas = MutableStateFlow<List<ReglaOpcion>>(emptyList())

    /** Motivos manuales vigentes en la fecha elegida. */
    val reglasVigentes: StateFlow<List<ReglaOpcion>> = combine(reglas, fecha) { todas, fecha ->
        todas.filter { it.vigenteEn(fecha) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _errores = MutableStateFlow<Map<CampoMulta, String>>(emptyMap())
    val errores: StateFlow<Map<CampoMulta, String>> = _errores.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _events = Channel<MultaFormEvent>(Channel.BUFFERED)
    val events: Flow<MultaFormEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            reglas.value = runCatching { multaRepository.reglasParaManual() }.getOrDefault(emptyList())
        }
    }

    fun reglaSeleccionada(): ReglaOpcion? = reglas.value.firstOrNull { it.reglaId == reglaId.value }

    fun onComuneroSelected(id: String) {
        savedStateHandle[KEY_COMUNERO] = id
        limpiarError(CampoMulta.COMUNERO)
    }

    /** Precarga el importe con el valor referencial salvo que el usuario ya lo haya cambiado. */
    fun onReglaSelected(regla: ReglaOpcion) {
        savedStateHandle[KEY_REGLA] = regla.reglaId
        if (savedStateHandle.get<Boolean>(KEY_IMPORTE_EDITADO) != true || importe.value.isBlank()) {
            savedStateHandle[KEY_IMPORTE] = Dinero.aTexto(regla.valorReferencial)
            savedStateHandle[KEY_IMPORTE_EDITADO] = false
            limpiarError(CampoMulta.IMPORTE)
        }
        limpiarError(CampoMulta.REGLA)
    }

    /** Si el motivo elegido no está vigente en la nueva fecha, se deselecciona. */
    fun onFechaSelected(value: LocalDate) {
        savedStateHandle[KEY_FECHA] = value.toString()
        if (reglaSeleccionada()?.vigenteEn(value.toString()) == false) savedStateHandle[KEY_REGLA] = null
        limpiarError(CampoMulta.FECHA)
        limpiarError(CampoMulta.REGLA)
    }

    fun onImporteChanged(value: String) {
        savedStateHandle[KEY_IMPORTE] = value
        savedStateHandle[KEY_IMPORTE_EDITADO] = true
        limpiarError(CampoMulta.IMPORTE)
    }

    fun guardar() {
        if (_guardando.value || !puedeEditar.value) return
        _guardando.value = true
        viewModelScope.launch {
            val form = MultaForm(comuneroId.value, reglaId.value, fecha.value, importe.value)
            runCatching { multaRepository.guardarManual(form) }
                .onSuccess { resultado ->
                    when (resultado) {
                        is GuardarMultaResult.Guardada -> {
                            _errores.value = emptyMap()
                            _events.send(MultaFormEvent.Guardada)
                        }
                        is GuardarMultaResult.Invalida -> _errores.value = resultado.errores
                        is GuardarMultaResult.NoPermitido -> _events.send(MultaFormEvent.Fallo(resultado.motivo))
                    }
                }
                .onFailure { _events.send(MultaFormEvent.Fallo(it.message ?: it.javaClass.simpleName)) }
            _guardando.value = false
        }
    }

    private fun limpiarError(campo: CampoMulta) {
        if (campo in _errores.value) _errores.value = _errores.value - campo
    }

    companion object {
        private const val KEY_COMUNERO = "multa_comunero"
        private const val KEY_REGLA = "multa_regla"
        private const val KEY_FECHA = "multa_fecha"
        private const val KEY_IMPORTE = "multa_importe"
        private const val KEY_IMPORTE_EDITADO = "multa_importe_editado"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                MultaFormViewModel(
                    createSavedStateHandle(),
                    container.multaRepository,
                    container.comuneroRepository,
                    container.authRepository
                )
            }
        }
    }
}
