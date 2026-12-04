package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.AplicacionPago
import com.example.proyectoquinche.domain.model.CampoPago
import com.example.proyectoquinche.domain.model.MultaPorCobrar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistribuirPagoUseCaseTest {

    private val uc = DistribuirPagoUseCase()

    // Comunero con 3 multas (centavos): la de octubre ya tiene un abono de 5,00.
    private val septiembre = MultaPorCobrar("m-sep", "Inasistencia a asamblea", "2026-09-05", 1000, 0)
    private val octubre = MultaPorCobrar("m-oct", "Inasistencia a minga", "2026-10-18", 1500, 500)
    private val noviembre = MultaPorCobrar("m-nov", "Atraso reiterado", "2026-11-07", 500, 0)
    private val multas = listOf(noviembre, octubre, septiembre) // desordenadas a propósito

    private fun errores(monto: String, importes: Map<String, String>) =
        (uc.validar(monto, importes, multas) as ResultadoValidacionPago.Invalido).errores

    // --- Reparto automático ---------------------------------------------------------

    @Test
    fun repartoCubrePrimeroLaMultaMasAntigua() {
        assertEquals(mapOf("m-sep" to 1000L, "m-oct" to 500L), uc.distribuir(1500, multas))
    }

    @Test
    fun repartoHastaCubrirTodaLaDeuda() {
        assertEquals(mapOf("m-sep" to 1000L, "m-oct" to 1000L, "m-nov" to 500L), uc.distribuir(2500, multas))
    }

    @Test
    fun repartoNoPasaDelSaldoNiAplicaMontosNegativos() {
        assertEquals(mapOf("m-sep" to 1000L, "m-oct" to 1000L, "m-nov" to 500L), uc.distribuir(99_999, multas))
        assertTrue(uc.distribuir(0, multas).isEmpty())
        assertTrue(uc.distribuir(-100, multas).isEmpty())
    }

    // --- Validación -----------------------------------------------------------------

    @Test
    fun pagoValidoOrdenadoPorAntiguedad() {
        val r = uc.validar("15,50", mapOf("m-nov" to "5", "m-sep" to "10"), multas)
        // 10 + 5 = 15 ≠ 15,50 → inválido; se corrige abajo
        assertTrue(r is ResultadoValidacionPago.Invalido)

        val ok = uc.validar("15", mapOf("m-nov" to "5", "m-sep" to "10"), multas) as ResultadoValidacionPago.Valido
        assertEquals(1500L, ok.pago.monto)
        assertEquals(
            listOf(AplicacionPago("m-sep", 1000, cubreSaldo = true), AplicacionPago("m-nov", 500, cubreSaldo = true)),
            ok.pago.aplicaciones
        )
    }

    @Test
    fun abonoParcialNoCubreElSaldo() {
        val ok = uc.validar("3", mapOf("m-oct" to "3"), multas) as ResultadoValidacionPago.Valido
        assertEquals(listOf(AplicacionPago("m-oct", 300, cubreSaldo = false)), ok.pago.aplicaciones)
    }

    @Test
    fun completarUnaMultaParcialLaDejaPagada() {
        val ok = uc.validar("10", mapOf("m-oct" to "10,00"), multas) as ResultadoValidacionPago.Valido
        assertTrue(ok.pago.aplicaciones.single().cubreSaldo)
    }

    @Test
    fun montoInvalido() {
        assertEquals("Ingrese el monto recibido", errores("", mapOf("m-sep" to "10"))[CampoPago.MONTO])
        assertEquals("El monto no es válido", errores("diez", mapOf("m-sep" to "10"))[CampoPago.MONTO])
        assertEquals("El monto debe ser mayor a 0", errores("0", mapOf("m-sep" to "10"))[CampoPago.MONTO])
        assertEquals("Use máximo 2 decimales", errores("10,555", mapOf("m-sep" to "10"))[CampoPago.MONTO])
    }

    @Test
    fun noSePuedeCobrarMasQueLaDeuda() {
        assertEquals(
            "El monto supera la deuda del comunero ($ 25,00)",
            errores("25,01", mapOf("m-sep" to "10"))[CampoPago.MONTO]
        )
    }

    @Test
    fun importeMayorAlSaldoDeLaMulta() {
        assertEquals(
            "El importe de la multa del 18/10/2026 supera su saldo ($ 10,00)",
            errores("15", mapOf("m-oct" to "15"))[CampoPago.APLICACIONES]
        )
    }

    @Test
    fun loAplicadoDebeCoincidirConElMonto() {
        assertEquals(
            "Lo aplicado ($ 10,00) no coincide con el monto recibido ($ 12,00)",
            errores("12", mapOf("m-sep" to "10"))[CampoPago.APLICACIONES]
        )
    }

    @Test
    fun sinMultasConImporte() {
        assertEquals(
            "Seleccione al menos una multa con un importe",
            errores("10", mapOf("m-sep" to "", "m-oct" to "0"))[CampoPago.APLICACIONES]
        )
    }

    @Test
    fun multaSinSaldoOCanceladaNoSePuedeIncluir() {
        assertEquals(
            "Una de las multas seleccionadas ya no tiene saldo pendiente",
            errores("10", mapOf("m-pagada" to "10"))[CampoPago.APLICACIONES]
        )
    }

    @Test
    fun importeMalEscritoEnUnaMulta() {
        assertEquals("El importe de la multa del 05/09/2026 no es válido", errores("10", mapOf("m-sep" to "abc"))[CampoPago.APLICACIONES])
    }
}
