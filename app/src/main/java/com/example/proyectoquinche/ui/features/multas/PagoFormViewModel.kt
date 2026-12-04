package com.example.proyectoquinche.ui.features.multas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.proyectoquinche.domain.enums.AppModule
import com.example.proyectoquinche.domain.model.CampoPago
import com.example.proyectoquinche.domain.model.DeudaParaPago
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaPorCobrar
import com.example.proyectoquinche.domain.repository.AuthRepository
import com.example.proyectoquinche.domain.repository.PagoRepository
import com.example.proyectoquinche.domain.repository.RegistrarPagoResult
import com.example.proyectoquinche.domain.usecase.ConceptoPagoUseCase
import com.example.proyectoquinche.domain.usecase.DistribuirPagoUseCase
import com.example.proyectoquinche.domain.usecase.MultaEnPago
import com.example.proyectoquinche.domain.usecase.ResultadoValidacionPago
import com.example.proyectoquinche.ui.common.appContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** Una multa en el formulario de pago. */
data class FilaCobro(
    val multa: MultaPorCobrar,
    val seleccionada: Boolean,
    /** Importe escrito para esta multa. */
    val importe: String
)

data class PagoFormUiState(
    val cargando: Boolean = true,
    val deuda: DeudaParaPago? = null,
    val filas: List<FilaCobro> = emptyList(),
    /** Suma de los importes escritos que se pueden leer, en centavos. */
    val aplicado: Long = 0,
    val puedeEditar: Boolean = false
) {
    val deudaResultante: Long get() = ((deuda?.total ?: 0) - aplicado).coerceAtLeast(0)
}

/** Resumen que se muestra antes de confirmar el pago. */
data class ResumenPago(
    val monto: Long,
    val concepto: String,
    val lineas: List<LineaResumen>,
    val deudaResultante: Long
)

data class LineaResumen(val motivo: String, val fechaEmision: String, val importe: Long, val cubreSaldo: Boolean, val saldoRestante: Long)

sealed interface PagoFormEvent {
    data object Registrado : PagoFormEvent
    data class Fallo(val mensaje: String) : PagoFormEvent
}

/** Cobro de multas de un comunero: monto recibido y su reparto entre las multas con saldo. */
class PagoFormViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val pagoRepository: PagoRepository,
    authRepository: AuthRepository,
    private val distribuir: DistribuirPagoUseCase = DistribuirPagoUseCase(),
    private val concepto: ConceptoPagoUseCase = ConceptoPagoUseCase()
) : ViewModel() {

    private val comuneroId: String = requireNotNull(savedStateHandle["comuneroId"])
    private val multaInicial: String? = savedStateHandle["multaId"]

    /** Se genera una sola vez por formulario: si se envía dos veces, el pago no se duplica. */
    private val movimientoId: String = savedStateHandle.get<String>(KEY_ID)
        ?: UUID.randomUUID().toString().also { savedStateHandle[KEY_ID] = it }

    val monto: StateFlow<String> = savedStateHandle.getStateFlow(KEY_MONTO, "")
    private val seleccion: StateFlow<ArrayList<String>> = savedStateHandle.getStateFlow(KEY_SELECCION, ArrayList())
    private val importes: StateFlow<HashMap<String, String>> = savedStateHandle.getStateFlow(KEY_IMPORTES, HashMap())
    private val cargado: StateFlow<Boolean> = savedStateHandle.getStateFlow(KEY_CARGADO, false)

    private val deuda: StateFlow<DeudaParaPago?> = pagoRepository.observeDeuda(comuneroId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<PagoFormUiState> = combine(
        deuda, seleccion, importes, cargado, authRepository.session
    ) { deuda, seleccion, importes, cargado, user ->
        val filas = deuda?.multas.orEmpty().map { FilaCobro(it, it.multaId in seleccion, importes[it.multaId].orEmpty()) }
        PagoFormUiState(
            cargando = !cargado,
            deuda = deuda,
            filas = filas,
            aplicado = filas.filter { it.seleccionada }.sumOf { centavos(it.importe) ?: 0 },
            puedeEditar = user?.role?.puedeEditar(AppModule.MULTAS) == true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PagoFormUiState())

    private val _errores = MutableStateFlow<Map<CampoPago, String>>(emptyMap())
    val errores: StateFlow<Map<CampoPago, String>> = _errores.asStateFlow()

    /** null = sin confirmación abierta. */
    private val _resumen = MutableStateFlow<ResumenPago?>(null)
    val resumen: StateFlow<ResumenPago?> = _resumen.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _events = Channel<PagoFormEvent>(Channel.BUFFERED)
    val events: Flow<PagoFormEvent> = _events.receiveAsFlow()

    init {
        if (!cargado.value) viewModelScope.launch { cargarInicial() }
    }

    /** Selecciona la multa de origen (con su saldo como monto) o todas las multas con saldo. */
    private suspend fun cargarInicial() {
        val multas = pagoRepository.observeDeuda(comuneroId).first()?.multas.orEmpty()
        val inicial = multas.firstOrNull { it.multaId == multaInicial }
        savedStateHandle[KEY_SELECCION] = ArrayList(if (inicial != null) listOf(inicial.multaId) else multas.map { it.multaId })
        if (inicial != null) {
            savedStateHandle[KEY_MONTO] = Dinero.aTexto(inicial.saldo)
            repartir(multas)
        }
        savedStateHandle[KEY_CARGADO] = true
    }

    /** Al cambiar el monto, se reparte automáticamente desde la multa más antigua. */
    fun onMontoChanged(value: String) {
        savedStateHandle[KEY_MONTO] = value
        repartir(deuda.value?.multas.orEmpty())
        _errores.value = emptyMap()
    }

    /** Marcar o desmarcar una multa vuelve a repartir el monto entre las seleccionadas. */
    fun onSeleccionChanged(multaId: String, seleccionada: Boolean) {
        val nueva = ArrayList(seleccion.value.filter { it != multaId })
        if (seleccionada) nueva += multaId
        savedStateHandle[KEY_SELECCION] = nueva
        repartir(deuda.value?.multas.orEmpty())
        _errores.value = _errores.value - CampoPago.APLICACIONES
    }

    /** Ajuste manual del importe de una multa (no se vuelve a repartir). */
    fun onImporteChanged(multaId: String, value: String) {
        savedStateHandle[KEY_IMPORTES] = HashMap(importes.value).apply { put(multaId, value) }
        _errores.value = _errores.value - CampoPago.APLICACIONES
    }

    /** Valida y, si todo está bien, abre la confirmación. */
    fun revisar() {
        val multas = deuda.value?.multas.orEmpty()
        when (val r = distribuir.validar(monto.value, importesSeleccionados(), multas)) {
            is ResultadoValidacionPago.Invalido -> _errores.value = r.errores
            is ResultadoValidacionPago.Valido -> {
                val porId = multas.associateBy { it.multaId }
                val lineas = r.pago.aplicaciones.map {
                    val multa = porId.getValue(it.multaId)
                    LineaResumen(multa.motivo, multa.fechaEmision, it.importe, it.cubreSaldo, multa.saldo - it.importe)
                }
                _resumen.value = ResumenPago(
                    monto = r.pago.monto,
                    concepto = concepto(lineas.map { MultaEnPago(it.fechaEmision, it.cubreSaldo) }),
                    lineas = lineas,
                    deudaResultante = multas.sumOf { it.saldo } - r.pago.monto
                )
            }
        }
    }

    fun cerrarResumen() {
        if (!_guardando.value) _resumen.value = null
    }

    fun confirmar() {
        if (_guardando.value || !state.value.puedeEditar) return
        _guardando.value = true
        viewModelScope.launch {
            val resultado = runCatching {
                pagoRepository.registrar(movimientoId, comuneroId, monto.value, importesSeleccionados())
            }.getOrElse { RegistrarPagoResult.NoPermitido(it.message ?: it.javaClass.simpleName) }
            _guardando.value = false
            _resumen.value = null
            when (resultado) {
                RegistrarPagoResult.Registrado, RegistrarPagoResult.YaRegistrado -> _events.send(PagoFormEvent.Registrado)
                is RegistrarPagoResult.Invalido -> _errores.value = resultado.errores
                is RegistrarPagoResult.NoPermitido -> _events.send(PagoFormEvent.Fallo(resultado.motivo))
            }
        }
    }

    private fun repartir(multas: List<MultaPorCobrar>) {
        val seleccionadas = multas.filter { it.multaId in seleccion.value }
        val reparto = distribuir.distribuir(centavos(monto.value) ?: 0, seleccionadas)
        savedStateHandle[KEY_IMPORTES] = HashMap(seleccionadas.associate { it.multaId to (reparto[it.multaId]?.let(Dinero::aTexto) ?: "") })
    }

    private fun importesSeleccionados(): Map<String, String> =
        importes.value.filterKeys { it in seleccion.value }

    /** Centavos de un texto válido con máximo 2 decimales; null si no se puede leer. */
    private fun centavos(texto: String): Long? =
        Dinero.parsear(texto)?.takeIf { it.stripTrailingZeros().scale() <= 2 }?.let(Dinero::aCentavos)

    companion object {
        private const val KEY_ID = "pago_movimiento_id"
        private const val KEY_MONTO = "pago_monto"
        private const val KEY_SELECCION = "pago_seleccion"
        private const val KEY_IMPORTES = "pago_importes"
        private const val KEY_CARGADO = "pago_cargado"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer
                PagoFormViewModel(createSavedStateHandle(), container.pagoRepository, container.authRepository)
            }
        }
    }
}
