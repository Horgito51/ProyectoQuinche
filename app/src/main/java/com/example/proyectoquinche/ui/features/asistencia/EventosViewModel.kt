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
import com.example.proyectoquinche.domain.model.EventoResumen
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.EventoRepository
import com.example.proyectoquinche.ui.common.appContainer
import com.example.proyectoquinche.util.TextNormalizer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class EventosUiState(
    val cargando: Boolean = true,
    val eventos: List<EventoResumen> = emptyList(),
    val total: Int = 0,
    val totalPorTipo: Map<TipoEvento, Int> = emptyMap(),
    /** null = todos los tipos. */
    val filtro: TipoEvento? = null,
    val puedeEditar: Boolean = false
)

class EventosViewModel(
    private val savedStateHandle: SavedStateHandle,
    eventoRepository: EventoRepository,
    authRepository: AuthRepository
) : ViewModel() {

    /** Búsqueda y filtro sobreviven a la rotación y a la muerte del proceso. */
    val busqueda: StateFlow<String> = savedStateHandle.getStateFlow(KEY_BUSQUEDA, "")
    private val filtro: StateFlow<TipoEvento?> = savedStateHandle.getStateFlow(KEY_FILTRO, null)

    val state: StateFlow<EventosUiState> = combine(
        eventoRepository.observeEventos(),
        busqueda,
        filtro,
        authRepository.session
    ) { todos, busqueda, filtro, user ->
        val visibles = todos.filter { evento ->
            (filtro == null || evento.tipoEvento == filtro) && TextNormalizer.matches(
                busqueda,
                evento.descripcion,
                evento.tipoEvento.etiqueta(),
                formatoFecha(evento.fecha)
            )
        }
        EventosUiState(
            cargando = false,
            eventos = visibles,
            total = todos.size,
            totalPorTipo = todos.mapNotNull { it.tipoEvento }.groupingBy { it }.eachCount(),
            filtro = filtro,
            puedeEditar = user?.role?.puedeEditar(AppModule.ASISTENCIAS) == true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EventosUiState())

    fun onBusquedaChanged(value: String) {
        savedStateHandle[KEY_BUSQUEDA] = value
    }

    fun onFiltroChanged(value: TipoEvento?) {
        savedStateHandle[KEY_FILTRO] = value
    }

    companion object {
        private const val KEY_BUSQUEDA = "busqueda"
        private const val KEY_FILTRO = "filtro"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                EventosViewModel(createSavedStateHandle(), container.eventoRepository, container.authRepository)
            }
        }
    }
}
