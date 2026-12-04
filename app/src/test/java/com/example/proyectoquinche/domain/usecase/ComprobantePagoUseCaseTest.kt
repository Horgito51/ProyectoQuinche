package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.EstadoPagoMulta
import com.example.proyectoquinche.domain.model.LineaPago
import com.example.proyectoquinche.domain.model.PagoDetalle
import com.example.proyectoquinche.domain.model.PagoResumen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComprobantePagoUseCaseTest {

    private val comprobante = ComprobantePagoUseCase()

    private fun detalle(pendiente: Boolean) = PagoDetalle(
        pago = PagoResumen(
            movimientoId = "cfc9eda3-cd94-43f0-a232-846676f21f24",
            fecha = "2026-10-31T13:05:00",
            concepto = "Pago de 2 multas pendientes",
            monto = 2500,
            comuneroId = "c1",
            nombres = "José Vicente",
            apellidos = "Tipán Imbaquingo",
            codigoComunero = "SJQ-007",
            registradoPorNombre = "Rosa Tesorera",
            multasCubiertas = 2,
            syncStatus = if (pendiente) SyncStatus.PENDING else SyncStatus.SYNCED
        ),
        lineas = listOf(
            LineaPago("m1", "Inasistencia a asamblea", "2026-09-05", 1000, EstadoPagoMulta.PAGADA),
            LineaPago("m2", "Inasistencia a minga", "2026-10-18", 1500, EstadoPagoMulta.PAGADA)
        )
    )

    @Test
    fun textoDelComprobante() {
        val esperado = """
            COMUNA SAN JOSÉ DEL QUINCHE
            Comprobante de pago de multas
            N.º CFC9EDA3

            Fecha: 31/10/2026 13:05
            Comunero: José Vicente Tipán Imbaquingo (SJQ-007)
            Concepto: Pago de 2 multas pendientes

            Multas:
            • Inasistencia a asamblea del 05/09/2026: $ 10,00
            • Inasistencia a minga del 18/10/2026: $ 15,00

            TOTAL PAGADO: $ 25,00
            Recibido por: Rosa Tesorera
        """.trimIndent()
        assertEquals(esperado, comprobante(detalle(pendiente = false)))
    }

    @Test
    fun pagoPendienteLoIndica() {
        assertTrue(comprobante(detalle(pendiente = true)).endsWith("(Registrado en el dispositivo; pendiente de envío al servidor)"))
    }

    @Test
    fun multaQueYaNoEstaEnElDispositivo() {
        val d = detalle(false).copy(lineas = listOf(LineaPago("mx", null, null, 2500, null)))
        assertTrue(comprobante(d).contains("• Multa: $ 25,00"))
    }
}
