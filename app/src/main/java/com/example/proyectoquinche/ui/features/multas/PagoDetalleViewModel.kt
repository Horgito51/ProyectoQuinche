package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.model.PagoDetalle
import com.example.proyectoquinche.domain.repository.PagoRepository
import com.example.proyectoquinche.domain.usecase.ComprobantePagoUseCase
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class PagoDetalleUiState(
    val cargando: Boolean = true,
    val detalle: PagoDetalle? = null,
    /** Número corto del comprobante. */
    val numero: String = ""
)

class PagoDetalleViewModel(
    savedStateHandle: SavedStateHandle,
    pagoRepository: PagoRepository,
    private val comprobante: ComprobantePagoUseCase = ComprobantePagoUseCase()
) : ViewModel() {

    private val movimientoId: String = requireNotNull(savedStateHandle["movimientoId"])

    val state: StateFlow<PagoDetalleUiState> = pagoRepository.observePago(movimientoId)
        .map { PagoDetalleUiState(cargando = false, detalle = it, numero = comprobante.numero(movimientoId)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PagoDetalleUiState())

    /** Texto del comprobante para compartir; null si el pago no está cargado. */
    fun textoComprobante(): String? = state.value.detalle?.let { comprobante(it) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { PagoDetalleViewModel(createSavedStateHandle(), appContainer.pagoRepository) }
        }
    }
}
