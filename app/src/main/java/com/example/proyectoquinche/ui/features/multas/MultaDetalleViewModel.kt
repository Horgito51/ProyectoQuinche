package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.CancelarMultaResult
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.ui.common.appContainer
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

data class MultaDetalleUiState(
    val cargando: Boolean = true,
    val detalle: MultaDetalle? = null,
    /** Rol con permiso y multa vigente sin abonos. */
    val puedeCancelar: Boolean = false,
    /** Rol con permiso y multa vigente con saldo. */
    val puedeCobrar: Boolean = false
)

/** Estado del diálogo de cancelación. */
data class CancelacionUi(
    val procesando: Boolean = false,
    /** Error del motivo escrito. */
    val error: String? = null
)

class MultaDetalleViewModel(
    savedStateHandle: SavedStateHandle,
    private val multaRepository: MultaRepository,
    authRepository: AuthRepository
) : ViewModel() {

    private val multaId: String = requireNotNull(savedStateHandle["multaId"])

    val state: StateFlow<MultaDetalleUiState> = combine(
        multaRepository.observeMulta(multaId),
        authRepository.session
    ) { detalle, user ->
        val puedeEditar = user?.role?.puedeEditar(AppModule.MULTAS) == true
        MultaDetalleUiState(
            cargando = false,
            detalle = detalle,
            puedeCancelar = detalle?.cancelable == true && puedeEditar,
            puedeCobrar = detalle != null && detalle.saldo > 0 && puedeEditar
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MultaDetalleUiState())

    /** null = diálogo cerrado. */
    private val _cancelacion = MutableStateFlow<CancelacionUi?>(null)
    val cancelacion: StateFlow<CancelacionUi?> = _cancelacion.asStateFlow()

    private val _mensajes = Channel<String>(Channel.BUFFERED)
    val mensajes: Flow<String> = _mensajes.receiveAsFlow()

    fun abrirCancelacion() {
        if (state.value.puedeCancelar) _cancelacion.value = CancelacionUi()
    }

    fun cerrarCancelacion() {
        if (_cancelacion.value?.procesando != true) _cancelacion.value = null
    }

    fun limpiarErrorMotivo() {
        _cancelacion.value?.let { if (it.error != null) _cancelacion.value = it.copy(error = null) }
    }

    fun cancelar(motivo: String) {
        val actual = _cancelacion.value ?: return
        if (actual.procesando) return
        _cancelacion.value = actual.copy(procesando = true, error = null)
        viewModelScope.launch {
            val resultado = runCatching { multaRepository.cancelar(multaId, motivo) }
                .getOrElse { CancelarMultaResult.NoPermitido(it.message ?: it.javaClass.simpleName) }
            when (resultado) {
                CancelarMultaResult.Cancelada -> {
                    _cancelacion.value = null
                    _mensajes.send("Multa cancelada. Se enviará al servidor cuando haya conexión.")
                }
                is CancelarMultaResult.Invalida -> _cancelacion.value = CancelacionUi(error = resultado.mensaje)
                is CancelarMultaResult.NoPermitido -> {
                    _cancelacion.value = null
                    _mensajes.send(resultado.motivo)
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                MultaDetalleViewModel(createSavedStateHandle(), container.multaRepository, container.authRepository)
            }
        }
    }
}
