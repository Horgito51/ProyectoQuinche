package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.model.RevisionCancelacion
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

data class RevisarUiState(
    val cargando: Boolean = true,
    val revisiones: List<RevisionCancelacion> = emptyList(),
    val puedeEditar: Boolean = false
)

class CancelacionesRevisarViewModel(
    private val multaRepository: MultaRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val state: StateFlow<RevisarUiState> = combine(multaRepository.observeRevisiones(), authRepository.session) { revisiones, user ->
        RevisarUiState(false, revisiones, user?.role?.puedeEditar(AppModule.MULTAS) == true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RevisarUiState())

    private val _procesando = MutableStateFlow(false)
    val procesando: StateFlow<Boolean> = _procesando.asStateFlow()

    private val _mensajes = Channel<String>(Channel.BUFFERED)
    val mensajes: Flow<String> = _mensajes.receiveAsFlow()

    fun aplicar(anulacionId: String, multaId: String) {
        if (_procesando.value) return
        _procesando.value = true
        viewModelScope.launch {
            val resultado = runCatching { multaRepository.aplicarAnulacion(anulacionId, multaId) }
                .getOrElse { CancelarMultaResult.NoPermitido(it.message ?: it.javaClass.simpleName) }
            _mensajes.send(
                when (resultado) {
                    CancelarMultaResult.Cancelada -> "Cancelación aplicada a la multa."
                    is CancelarMultaResult.Invalida -> resultado.mensaje
                    is CancelarMultaResult.NoPermitido -> resultado.motivo
                }
            )
            _procesando.value = false
        }
    }

    fun descartar(anulacionId: String) {
        viewModelScope.launch { multaRepository.descartarRevision(anulacionId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                CancelacionesRevisarViewModel(container.multaRepository, container.authRepository)
            }
        }
    }
}
