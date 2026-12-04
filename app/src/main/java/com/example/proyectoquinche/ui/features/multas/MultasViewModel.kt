package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.model.EstadoPagoMulta
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.MultaRepository
import com.example.proyectoquinche.ui.common.appContainer
import com.example.proyectoquinche.util.TextNormalizer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class MultasUiState(
    val cargando: Boolean = true,
    val multas: List<MultaResumen> = emptyList(),
    val total: Int = 0,
    val totalPorEstado: Map<EstadoPagoMulta, Int> = emptyMap(),
    /** null = todos los estados. */
    val filtro: EstadoPagoMulta? = null,
    val puedeEditar: Boolean = false
)

class MultasViewModel(
    private val savedStateHandle: SavedStateHandle,
    multaRepository: MultaRepository,
    authRepository: AuthRepository
) : ViewModel() {

    /** Búsqueda y filtro sobreviven a la rotación y a la muerte del proceso. */
    val busqueda: StateFlow<String> = savedStateHandle.getStateFlow(KEY_BUSQUEDA, "")
    private val filtro: StateFlow<EstadoPagoMulta?> = savedStateHandle.getStateFlow(KEY_FILTRO, null)

    val state: StateFlow<MultasUiState> = combine(
        multaRepository.observeMultas(),
        busqueda,
        filtro,
        authRepository.session
    ) { todas, busqueda, filtro, user ->
        val visibles = todas.filter { multa ->
            (filtro == null || multa.estado == filtro) && TextNormalizer.matches(
                busqueda,
                multa.nombreCompleto,
                multa.codigoComunero,
                multa.motivo,
                formatoDia(multa.fechaEmision)
            )
        }
        MultasUiState(
            cargando = false,
            multas = visibles,
            total = todas.size,
            totalPorEstado = todas.groupingBy { it.estado }.eachCount(),
            filtro = filtro,
            puedeEditar = user?.role?.puedeEditar(AppModule.MULTAS) == true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MultasUiState())

    fun onBusquedaChanged(value: String) {
        savedStateHandle[KEY_BUSQUEDA] = value
    }

    fun onFiltroChanged(value: EstadoPagoMulta?) {
        savedStateHandle[KEY_FILTRO] = value
    }

    companion object {
        private const val KEY_BUSQUEDA = "busqueda"
        private const val KEY_FILTRO = "filtro"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                MultasViewModel(createSavedStateHandle(), container.multaRepository, container.authRepository)
            }
        }
    }
}
