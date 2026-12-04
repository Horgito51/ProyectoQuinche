package com.example.proyectoquinche.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EstaCanceladaUseCaseTest {

    private val estaCancelada = EstaCanceladaUseCase()

    private fun inasistencia(id: String, asistencia: String) = MultaRef(id, asistencia, "Inasistencia a minga")
    private fun atraso(id: String, asistencia: String) = MultaRef(id, asistencia, "Atraso reiterado")
    private fun manual(id: String) = MultaRef(id, null, "Incumplimiento de comisión asignada")

    @Test
    fun seCancelaPorMultaId() {
        val r = estaCancelada(listOf(manual("m1"), manual("m2")), listOf(AnulacionRef("a1", "m1", null, null)))
        assertEquals(mapOf("m1" to "a1"), r)
    }

    @Test
    fun multaRegeneradaConOtroIdSigueCanceladaPorSuFalta() {
        // Mari borró m-vieja y creó m-nueva para la misma asistencia (cambio de fecha del evento).
        val anulacion = AnulacionRef("a1", multaId = null, asistenciaId = "as1", esInasistencia = true)
        val r = estaCancelada(listOf(inasistencia("m-nueva", "as1")), listOf(anulacion))
        assertEquals(mapOf("m-nueva" to "a1"), r)
    }

    @Test
    fun laRegeneradaTambienSeReconoceSiLaAnulacionConservaElIdViejo() {
        val anulacion = AnulacionRef("a1", multaId = "m-vieja", asistenciaId = "as1", esInasistencia = true)
        val r = estaCancelada(listOf(inasistencia("m-nueva", "as1")), listOf(anulacion))
        assertEquals(mapOf("m-nueva" to "a1"), r)
    }

    @Test
    fun otraCategoriaEnLaMismaAsistenciaNoHeredaLaCancelacion() {
        // Una FALTA cancelada que pasó a ATRASO y luego generó atraso reiterado.
        val anulacion = AnulacionRef("a1", null, "as1", esInasistencia = true)
        assertTrue(estaCancelada(listOf(atraso("m2", "as1")), listOf(anulacion)).isEmpty())
    }

    @Test
    fun multaManualSoloSeCancelaPorId() {
        val anulacion = AnulacionRef("a1", multaId = "otra", asistenciaId = null, esInasistencia = null)
        assertTrue(estaCancelada(listOf(manual("m1")), listOf(anulacion)).isEmpty())
    }

    @Test
    fun multasDeOtrasAsistenciasNoSeVenAfectadas() {
        val anulacion = AnulacionRef("a1", "m1", "as1", true)
        val r = estaCancelada(listOf(inasistencia("m1", "as1"), inasistencia("m2", "as2")), listOf(anulacion))
        assertEquals(mapOf("m1" to "a1"), r)
    }

    @Test
    fun huerfanasSonLasQueNoCancelanNingunaMulta() {
        val usada = AnulacionRef("a1", "m1", null, null)
        val huerfana = AnulacionRef("a2", null, "as9", false)
        val r = estaCancelada.huerfanas(listOf(manual("m1"), atraso("m2", "as2")), listOf(usada, huerfana))
        assertEquals(listOf(huerfana), r)
    }

    @Test
    fun faltaDevuelveAsistenciaYCategoria() {
        assertEquals("as1" to true, estaCancelada.falta(inasistencia("m1", "as1")))
        assertEquals("as1" to false, estaCancelada.falta(atraso("m1", "as1")))
        assertEquals(null, estaCancelada.falta(manual("m1")))
    }
}
