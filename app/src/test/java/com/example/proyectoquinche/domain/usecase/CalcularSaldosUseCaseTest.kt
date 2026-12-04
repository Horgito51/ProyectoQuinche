package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Cancelacion
import com.example.proyectoquinche.domain.model.EstadoPagoMulta
import com.example.proyectoquinche.domain.model.MultaResumen
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcularSaldosUseCaseTest {

    private val calcular = CalcularSaldosUseCase()

    private fun multa(
        id: String,
        comunero: String,
        importe: Long,
        abonado: Long = 0,
        cancelada: Boolean = false,
        nombres: String = "Nombre $comunero"
    ) = MultaResumen(
        multaId = id,
        comuneroId = comunero,
        nombres = nombres,
        apellidos = "Apellido",
        codigoComunero = null,
        motivo = "Inasistencia a asamblea",
        importe = importe,
        abonado = abonado,
        fechaEmision = "2026-11-07",
        asistenciaId = "as-$id",
        syncStatus = SyncStatus.SYNCED,
        cancelacion = if (cancelada) Cancelacion("an-$id", "Error", "2026-11-08T10:00:00", "u1") else null
    )

    @Test
    fun saldoYEstadoDeCadaMulta() {
        assertEquals(EstadoPagoMulta.PENDIENTE, multa("1", "c", 1000).estado)
        assertEquals(500L, multa("1", "c", 1000, abonado = 500).saldo)
        assertEquals(EstadoPagoMulta.PARCIAL, multa("1", "c", 1000, abonado = 500).estado)
        assertEquals(0L, multa("1", "c", 1000, abonado = 1000).saldo)
        assertEquals(EstadoPagoMulta.PAGADA, multa("1", "c", 1000, abonado = 1000).estado)
        assertEquals(0L, multa("1", "c", 1000, cancelada = true).saldo)
        assertEquals(EstadoPagoMulta.CANCELADA, multa("1", "c", 1000, cancelada = true).estado)
    }

    @Test
    fun deudaPorComuneroOrdenadaDeMayorAMenor() {
        val r = calcular(
            listOf(
                multa("1", "a", 1000),
                multa("2", "a", 1500, abonado = 500),
                multa("3", "b", 1500),
                multa("4", "b", 1000, abonado = 1000),
                multa("5", "c", 500, abonado = 500)
            )
        )
        assertEquals(3500L, r.total)
        assertEquals(listOf("a" to 2000L, "b" to 1500L), r.deudores.map { it.comuneroId to it.deuda })
        assertEquals(2, r.deudores.first().multasConSaldo)
        assertEquals(2, r.comunerosConDeuda)
    }

    @Test
    fun lasMultasCanceladasNoSumanALaDeuda() {
        val r = calcular(listOf(multa("1", "a", 1000, cancelada = true), multa("2", "a", 500)))
        assertEquals(500L, r.total)
        assertEquals(1, r.deudores.single().multasConSaldo)
    }

    @Test
    fun comuneroSinDeudaNoApareceEnDeudores() {
        val r = calcular(listOf(multa("1", "a", 1000, cancelada = true)))
        assertEquals(0L, r.total)
        assertEquals(emptyList<Any>(), r.deudores)
    }

    @Test
    fun excedenteSeDetectaYNoGeneraSaldoNegativo() {
        val r = calcular(listOf(multa("1", "a", 1000, abonado = 1500), multa("2", "a", 500)))
        assertEquals(500L, r.total)
        assertEquals(1, r.multasConExcedente)
    }

    @Test
    fun empateDeDeudaSeOrdenaPorNombre() {
        val r = calcular(listOf(multa("1", "b", 1000, nombres = "Zoila"), multa("2", "a", 1000, nombres = "Ana")))
        assertEquals(listOf("a", "b"), r.deudores.map { it.comuneroId })
    }

    @Test
    fun deudaDeUnComunero() {
        val multas = listOf(multa("1", "a", 1000), multa("2", "a", 300, abonado = 100), multa("3", "b", 999))
        assertEquals(1200L, calcular.deudaDe("a", multas))
    }
}
