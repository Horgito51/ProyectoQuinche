package com.example.proyectoquinche.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

/** Los conceptos siguen los formatos de los 44 pagos de datos_semilla.sql. */
class ConceptoPagoUseCaseTest {

    private val concepto = ConceptoPagoUseCase()

    @Test
    fun pagoCompletoDeUnaMulta() {
        assertEquals("Pago de multa del 07/11/2026", concepto(listOf(MultaEnPago("2026-11-07", cubreSaldo = true))))
    }

    @Test
    fun abonoParcialAUnaMulta() {
        assertEquals("Abono a multa del 25/10/2026", concepto(listOf(MultaEnPago("2026-10-25", cubreSaldo = false))))
    }

    @Test
    fun pagoDeVariasMultas() {
        val multas = listOf(MultaEnPago("2026-09-05", true), MultaEnPago("2026-10-18", true))
        assertEquals("Pago de 2 multas pendientes", concepto(multas))
    }

    @Test(expected = IllegalArgumentException::class)
    fun sinMultasNoHayConcepto() {
        concepto(emptyList())
    }
}
