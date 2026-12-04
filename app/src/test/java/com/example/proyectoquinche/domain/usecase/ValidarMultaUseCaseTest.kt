package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaValidada
import com.example.proyectoquinche.domain.model.ReglaOpcion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ValidarMultaUseCaseTest {

    private val validar = ValidarMultaUseCase { LocalDate.of(2026, 12, 3) }

    // Reglas de datos_semilla.sql (valores en centavos)
    private val reglas = listOf(
        ReglaOpcion("r-comision", "Incumplimiento de comisión asignada", 1000, "2026-01-01", null),
        ReglaOpcion("r-asamblea", "Inasistencia a asamblea", 1000, "2026-01-01", null),
        ReglaOpcion("r-atraso", "Atraso reiterado", 500, "2026-01-01", null),
        ReglaOpcion("r-vieja", "Daño a bienes comunales", 2000, "2025-01-01", "2025-12-31")
    )
    private val activos = setOf("c1")

    private fun form(
        comuneroId: String? = "c1",
        reglaId: String? = "r-comision",
        fecha: String = "2026-11-09",
        importe: String = "10,00"
    ) = MultaForm(comuneroId, reglaId, fecha, importe)

    private fun errores(form: MultaForm): Map<CampoMulta, String> =
        (validar(form, reglas, activos) as ResultadoValidacionMulta.Invalida).errores

    @Test
    fun formularioCompletoEsValido() {
        val resultado = validar(form(importe = "12,5"), reglas, activos)

        assertEquals(
            ResultadoValidacionMulta.Valida(MultaValidada("c1", "r-comision", "2026-11-09", 1250)),
            resultado
        )
    }

    @Test
    fun laTesoreraPuedeCambiarElImporteDeLaRegla() {
        val resultado = validar(form(importe = "7"), reglas, activos) as ResultadoValidacionMulta.Valida
        assertEquals(700L, resultado.multa.importeCentavos)
    }

    @Test
    fun camposVaciosDanUnErrorPorCampo() {
        val e = errores(MultaForm(null, null, "", ""))
        assertEquals(setOf(CampoMulta.COMUNERO, CampoMulta.REGLA, CampoMulta.FECHA, CampoMulta.IMPORTE), e.keys)
    }

    @Test
    fun comuneroInactivoNoSePuedeMultar() {
        assertTrue(CampoMulta.COMUNERO in errores(form(comuneroId = "c-inactivo")))
    }

    @Test
    fun fechaFuturaNoEsValida() {
        assertEquals("La fecha no puede ser futura", errores(form(fecha = "2026-12-04"))[CampoMulta.FECHA])
    }

    @Test
    fun fechaMalEscritaNoEsValida() {
        assertEquals("La fecha no es válida", errores(form(fecha = "09/11/2026"))[CampoMulta.FECHA])
    }

    @Test
    fun reglasAutomaticasNoSePuedenUsarManualmente() {
        assertTrue(CampoMulta.REGLA in errores(form(reglaId = "r-asamblea")))
        assertTrue(CampoMulta.REGLA in errores(form(reglaId = "r-atraso")))
    }

    @Test
    fun reglaFueraDeVigenciaNoEsValida() {
        assertEquals(
            "El motivo no está vigente en la fecha seleccionada",
            errores(form(reglaId = "r-vieja"))[CampoMulta.REGLA]
        )
    }

    @Test
    fun importeDebeSerPositivoConMaximoDosDecimales() {
        assertEquals("El importe debe ser mayor a 0", errores(form(importe = "0"))[CampoMulta.IMPORTE])
        assertEquals("El importe debe ser mayor a 0", errores(form(importe = "0,00"))[CampoMulta.IMPORTE])
        assertEquals("Use máximo 2 decimales", errores(form(importe = "10,555"))[CampoMulta.IMPORTE])
        assertEquals("El importe no es válido", errores(form(importe = "diez"))[CampoMulta.IMPORTE])
    }

    @Test
    fun cerosALaDerechaNoCuentanComoDecimales() {
        val resultado = validar(form(importe = "10,5000"), reglas, activos) as ResultadoValidacionMulta.Valida
        assertEquals(1050L, resultado.multa.importeCentavos)
    }
}
