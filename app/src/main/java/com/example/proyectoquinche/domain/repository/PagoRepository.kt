package com.example.proyectoquinche.domain.repository

import com.example.proyectoquinche.domain.model.CampoPago
import com.example.proyectoquinche.domain.model.DeudaParaPago
import com.example.proyectoquinche.domain.model.PagoDetalle
import com.example.proyectoquinche.domain.model.PagoResumen
import kotlinx.coroutines.flow.Flow

interface PagoRepository {

    /** Todos los pagos de multas (movimientos "Multa pagada"), del más reciente al más antiguo. */
    fun observeHistorial(): Flow<List<PagoResumen>>

    /**
     * Pagos registrados en el dispositivo que aún no se subieron. Para el módulo de
     * caja: el saldo de caja debe sumarlos hasta que lleguen al servidor.
     */
    fun observePagosPendientes(): Flow<List<PagoResumen>>

    /** Un pago con las multas que cubrió y su estado actual; null si no existe. */
    fun observePago(movimientoId: String): Flow<PagoDetalle?>

    /** Multas vigentes con saldo del comunero, de la más antigua a la más reciente; null si no existe. */
    fun observeDeuda(comuneroId: String): Flow<DeudaParaPago?>

    /**
     * Registra un pago en una sola transacción: movimiento "Multa pagada" en
     * pago_multa, sus aplicaciones en pago_multa_detalle y la copia para el módulo
     * de eventos. Vuelve a validar contra los saldos actuales. [movimientoId] se
     * genera al abrir el formulario: si ya existe, el pago no se duplica.
     *
     * @param importes multa_id → importe escrito para cada multa seleccionada.
     */
    suspend fun registrar(
        movimientoId: String,
        comuneroId: String,
        montoTexto: String,
        importes: Map<String, String>
    ): RegistrarPagoResult
}

sealed interface RegistrarPagoResult {
    data object Registrado : RegistrarPagoResult
    /** El mismo pago ya se había guardado (doble envío). */
    data object YaRegistrado : RegistrarPagoResult
    data class Invalido(val errores: Map<CampoPago, String>) : RegistrarPagoResult
    data class NoPermitido(val motivo: String) : RegistrarPagoResult
}
