package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class MultaDetalleUiState(
    val cargando: Boolean = true,
    val detalle: MultaDetalle? = null
)

class MultaDetalleViewModel(
    savedStateHandle: SavedStateHandle,
    multaRepository: MultaRepository
) : ViewModel() {

    private val multaId: String = requireNotNull(savedStateHandle["multaId"])

    val state: StateFlow<MultaDetalleUiState> = multaRepository.observeMulta(multaId)
        .map { MultaDetalleUiState(cargando = false, detalle = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MultaDetalleUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MultaDetalleViewModel(createSavedStateHandle(), appContainer.multaRepository)
            }
        }
    }
}
