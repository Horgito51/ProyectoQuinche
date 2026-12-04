package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.PagoResumen
import org.junit.Assert.assertEquals
import org.junit.Test

class FiltrarPagosUseCaseTest {

    private val filtrar = FiltrarPagosUseCase()

    private fun pago(id: String, fecha: String, monto: Long, comunero: String = "c1", nombres: String = "Ana", pendiente: Boolean = false) =
        PagoResumen(
            movimientoId = id, fecha = fecha, concepto = "Pago de multa del 05/09/2026", monto = monto,
            comuneroId = comunero, nombres = nombres, apellidos = "Imbaquingo", codigoComunero = "SJQ-017",
            registradoPorNombre = "Tesorera", multasCubiertas = 1,
            syncStatus = if (pendiente) SyncStatus.PENDING else SyncStatus.SYNCED
        )

    private val pagos = listOf(
        pago("p1", "2026-10-31T23:59:00", 1000),
        pago("p2", "2026-11-01T08:00:00", 1500, comunero = "c2", nombres = "José"),
        pago("p3", "2026-11-30T18:00:00", 500, pendiente = true),
        pago("p4", "2026-12-01T00:00:00", 250)
    )

    @Test
    fun sinFiltrosDevuelveTodoYSumaElTotal() {
        val r = filtrar(pagos, FiltroPagos())
        assertEquals(4, r.cantidad)
        assertEquals(3250L, r.total)
    }

    @Test
    fun rangoDeFechasEsInclusivoYUsaSoloElDia() {
        val r = filtrar(pagos, FiltroPagos(desde = "2026-11-01", hasta = "2026-11-30"))
        assertEquals(listOf("p2", "p3"), r.pagos.map { it.movimientoId })
        assertEquals(2000L, r.total)
    }

    @Test
    fun soloDesdeOSoloHasta() {
        assertEquals(listOf("p3", "p4"), filtrar(pagos, FiltroPagos(desde = "2026-11-02")).pagos.map { it.movimientoId })
        assertEquals(listOf("p1"), filtrar(pagos, FiltroPagos(hasta = "2026-10-31")).pagos.map { it.movimientoId })
    }

    @Test
    fun porComuneroTextoYPendientes() {
        assertEquals(listOf("p2"), filtrar(pagos, FiltroPagos(comuneroId = "c2")).pagos.map { it.movimientoId })
        assertEquals(listOf("p2"), filtrar(pagos, FiltroPagos(texto = "jose")).pagos.map { it.movimientoId })
        assertEquals(listOf("p3"), filtrar(pagos, FiltroPagos(soloPendientes = true)).pagos.map { it.movimientoId })
    }
}
