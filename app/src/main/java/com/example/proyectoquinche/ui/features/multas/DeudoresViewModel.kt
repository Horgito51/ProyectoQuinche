package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.model.ResumenDeuda
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.ui.common.appContainer
import com.example.proyectoquinche.util.TextNormalizer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DeudoresUiState(
    val cargando: Boolean = true,
    /** Resumen completo (el total no depende de la búsqueda). */
    val resumen: ResumenDeuda = ResumenDeuda.VACIO,
    /** Deudores que coinciden con la búsqueda. */
    val visibles: List<com.example.proyectoquinche.domain.model.DeudaComunero> = emptyList()
)

class DeudoresViewModel(
    private val savedStateHandle: SavedStateHandle,
    multaRepository: MultaRepository
) : ViewModel() {

    val busqueda: StateFlow<String> = savedStateHandle.getStateFlow(KEY_BUSQUEDA, "")

    val state: StateFlow<DeudoresUiState> = combine(multaRepository.observeResumenDeuda(), busqueda) { resumen, busqueda ->
        DeudoresUiState(
            cargando = false,
            resumen = resumen,
            visibles = resumen.deudores.filter { TextNormalizer.matches(busqueda, it.nombreCompleto, it.codigoComunero) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeudoresUiState())

    fun onBusquedaChanged(value: String) {
        savedStateHandle[KEY_BUSQUEDA] = value
    }

    companion object {
        private const val KEY_BUSQUEDA = "busqueda"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DeudoresViewModel(createSavedStateHandle(), appContainer.multaRepository) }
        }
    }
}
