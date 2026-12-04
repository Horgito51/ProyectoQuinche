package com.example.proyectoquinche.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class DineroTest {

    @Test
    fun convierteDoubleACentavosSinErroresDeRedondeo() {
        assertEquals(30L, Dinero.aCentavos(0.1 + 0.2))
        assertEquals(1285L, Dinero.aCentavos(12.85))
        assertEquals(1000L, Dinero.aCentavos(10.0))
        assertEquals(2L, Dinero.aCentavos(0.015))
    }

    @Test
    fun centavosADouble() {
        assertEquals(12.85, Dinero.aDouble(1285), 0.0)
    }

    @Test
    fun parseaPuntoComaYSimboloDeMoneda() {
        assertEquals(BigDecimal("10"), Dinero.parsear("10"))
        assertEquals(BigDecimal("10.5"), Dinero.parsear("10,5"))
        assertEquals(BigDecimal("10.50"), Dinero.parsear(" $ 10.50 "))
    }

    @Test
    fun rechazaTextoQueNoEsUnImportePositivo() {
        assertNull(Dinero.parsear(""))
        assertNull(Dinero.parsear("abc"))
        assertNull(Dinero.parsear("-5"))
        assertNull(Dinero.parsear("1e3"))
        assertNull(Dinero.parsear("1.234,50"))
        assertNull(Dinero.parsear("12345678"))
    }

    @Test
    fun leeNumericDeSupabaseSinPasarPorDouble() {
        assertEquals(2500L, Dinero.desdeNumeric("25"))
        assertEquals(2250L, Dinero.desdeNumeric("22.5"))
        assertEquals(1285L, Dinero.desdeNumeric("12.85"))
        assertEquals(298000L, Dinero.desdeNumeric("2980.0"))
        assertEquals(BigDecimal("25.00"), Dinero.aDecimal(2500))
    }

    @Test
    fun formatoYTextoEditable() {
        assertEquals("$ 10,00", Dinero.formato(1000))
        assertEquals("$ 0,05", Dinero.formato(5))
        assertEquals("10,00", Dinero.aTexto(1000))
    }
}
