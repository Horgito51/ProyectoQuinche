package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.model.PagoResumen
import com.example.proyectoquinche.domain.repository.PagoRepository
import com.example.proyectoquinche.domain.usecase.FiltrarPagosUseCase
import com.example.proyectoquinche.domain.usecase.FiltroPagos
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class HistorialUiState(
    val cargando: Boolean = true,
    val pagos: List<PagoResumen> = emptyList(),
    /** Total cobrado en los pagos filtrados, en centavos. */
    val total: Long = 0,
    /** Pagos del comunero (o de todos) sin filtros. */
    val totalPagos: Int = 0,
    val pendientes: Int = 0,
    /** Nombre del comunero cuando el historial es de uno solo. */
    val comunero: String? = null,
    val desde: String? = null,
    val hasta: String? = null,
    val soloPendientes: Boolean = false
)

class HistorialPagosViewModel(
    private val savedStateHandle: SavedStateHandle,
    pagoRepository: PagoRepository,
    private val filtrar: FiltrarPagosUseCase = FiltrarPagosUseCase()
) : ViewModel() {

    /** Si llega desde las multas de un comunero, el historial muestra solo sus pagos. */
    val comuneroId: String? = savedStateHandle["comuneroId"]

    // Filtros en SavedStateHandle: sobreviven a la rotación y a la muerte del proceso.
    val busqueda: StateFlow<String> = savedStateHandle.getStateFlow(KEY_BUSQUEDA, "")
    private val desde: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_DESDE, null)
    private val hasta: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_HASTA, null)
    private val soloPendientes: StateFlow<Boolean> = savedStateHandle.getStateFlow(KEY_PENDIENTES, false)

    val state: StateFlow<HistorialUiState> = combine(
        pagoRepository.observeHistorial(), busqueda, desde, hasta, soloPendientes
    ) { todos, busqueda, desde, hasta, soloPendientes ->
        val base = comuneroId?.let { id -> todos.filter { it.comuneroId == id } } ?: todos
        val resultado = filtrar(base, FiltroPagos(desde, hasta, busqueda, soloPendientes))
        HistorialUiState(
            cargando = false,
            pagos = resultado.pagos,
            total = resultado.total,
            totalPagos = base.size,
            pendientes = base.count { it.pendiente },
            comunero = comuneroId?.let { base.firstOrNull()?.nombreCompleto },
            desde = desde,
            hasta = hasta,
            soloPendientes = soloPendientes
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorialUiState())

    fun onBusquedaChanged(value: String) {
        savedStateHandle[KEY_BUSQUEDA] = value
    }

    /** Si "desde" queda después de "hasta", se ajusta "hasta". */
    fun onDesdeSelected(value: LocalDate?) {
        savedStateHandle[KEY_DESDE] = value?.toString()
        val h = hasta.value
        if (value != null && h != null && value.toString() > h) savedStateHandle[KEY_HASTA] = value.toString()
    }

    /** Si "hasta" queda antes de "desde", se ajusta "desde". */
    fun onHastaSelected(value: LocalDate?) {
        savedStateHandle[KEY_HASTA] = value?.toString()
        val d = desde.value
        if (value != null && d != null && value.toString() < d) savedStateHandle[KEY_DESDE] = value.toString()
    }

    fun onSoloPendientesChanged(value: Boolean) {
        savedStateHandle[KEY_PENDIENTES] = value
    }

    companion object {
        private const val KEY_BUSQUEDA = "historial_busqueda"
        private const val KEY_DESDE = "historial_desde"
        private const val KEY_HASTA = "historial_hasta"
        private const val KEY_PENDIENTES = "historial_pendientes"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { HistorialPagosViewModel(createSavedStateHandle(), appContainer.pagoRepository) }
        }
    }
}
