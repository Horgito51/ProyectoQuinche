package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.AsistenciaParaMulta
import com.example.proyectoquinche.domain.model.MultaParaRevisar
import com.example.proyectoquinche.domain.model.ReglaParaMulta
import com.example.proyectoquinche.domain.usecase.GenerarMultasUseCase.Companion.ATRASOS_PARA_MULTA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class GenerarMultasUseCaseTest {

    private lateinit var generar: GenerarMultasUseCase

    private val reglas = listOf(
        regla("r-asamblea", "Inasistencia a asamblea", 10.0, "2025-01-01"),
        regla("r-minga-10", "Inasistencia a minga", 10.0, "2025-01-01", "2026-03-31"),
        regla("r-minga-15", "Inasistencia a minga", 15.0, "2026-04-01"),
        regla("r-votacion", "Inasistencia a votación", 10.0, "2025-01-01"),
        regla("r-atraso", "Atraso reiterado", 5.0, "2025-01-01"),
        regla("r-comision", "Incumplimiento de comisión asignada", 10.0, "2025-01-01")
    )

    @Before
    fun setUp() {
        var secuencia = 0
        generar = GenerarMultasUseCase { "nueva-${++secuencia}" }
    }

    // --- Inasistencias -------------------------------------------------------------------

    @Test
    fun faltaEnAsambleaGeneraMultaConLaReglaVigente() {
        val plan = generar("e1", listOf(asistencia("a1", estado = "FALTA")), emptyList(), reglas)

        val multa = plan.crear.single()
        assertEquals("r-asamblea", multa.reglaId)
        assertEquals("c1", multa.comuneroId)
        assertEquals("a1", multa.asistenciaId)
        assertEquals(10.0, multa.importeAplicado, 0.0)
        assertEquals("2026-05-10", multa.fechaEmision)
        assertTrue(plan.borrar.isEmpty())
    }

    @Test
    fun faltaEnVotacionGeneraMultaDeVotacion() {
        val plan = generar("e1", listOf(asistencia("a1", tipo = "VOTACION", estado = "FALTA")), emptyList(), reglas)

        assertEquals("r-votacion", plan.crear.single().reglaId)
    }

    @Test
    fun faltaEnMingaUsaElValorVigenteSegunLaFechaDelEvento() {
        val hastaMarzo = generar(
            "e1", listOf(asistencia("a1", fecha = "2026-03-31T08:00:00", tipo = "MINGA", estado = "FALTA")),
            emptyList(), reglas
        ).crear.single()
        val desdeAbril = generar(
            "e2", listOf(asistencia("a2", evento = "e2", fecha = "2026-04-01T08:00:00", tipo = "MINGA", estado = "FALTA")),
            emptyList(), reglas
        ).crear.single()

        assertEquals("r-minga-10", hastaMarzo.reglaId)
        assertEquals(10.0, hastaMarzo.importeAplicado, 0.0)
        assertEquals("r-minga-15", desdeAbril.reglaId)
        assertEquals(15.0, desdeAbril.importeAplicado, 0.0)
    }

    @Test
    fun reunionYComunicadoNoGeneranMultas() {
        for (tipo in listOf("REUNION", "COMUNICADO")) {
            val asistencias = listOf(asistencia("a-falta", tipo = tipo, estado = "FALTA", comunero = "c1")) +
                (1..ATRASOS_PARA_MULTA).map { atraso(it, tipo = tipo, comunero = "c2") }
            val ultimoEvento = "e$ATRASOS_PARA_MULTA"
            val plan = generar("e1", asistencias, emptyList(), reglas)
            val planAtrasos = generar(ultimoEvento, asistencias, emptyList(), reglas)

            assertTrue("$tipo no debe multar faltas", plan.crear.isEmpty())
            assertTrue("$tipo no debe multar atrasos", planAtrasos.crear.isEmpty())
        }
    }

    @Test
    fun noDuplicaSiLaAsistenciaYaTieneSuMulta() {
        val plan = generar(
            "e1", listOf(asistencia("a1", estado = "FALTA")),
            listOf(multa("m1", "r-asamblea", "a1")), reglas
        )

        assertTrue(plan.crear.isEmpty())
        assertTrue(plan.borrar.isEmpty())
    }

    @Test
    fun soloEvaluaLasAsistenciasDelEventoGuardado() {
        val plan = generar(
            "e1",
            listOf(
                asistencia("a0", evento = "e0", fecha = "2026-01-10T09:00:00", estado = "FALTA"),
                asistencia("a1", estado = "ASISTE")
            ),
            emptyList(), reglas
        )

        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun sinReglaVigenteNoCreaMultaYReportaElMotivo() {
        val sinVotacion = reglas.filterNot { it.reglaId == "r-votacion" }
        val plan = generar("e1", listOf(asistencia("a1", tipo = "VOTACION", estado = "FALTA")), emptyList(), sinVotacion)

        assertTrue(plan.crear.isEmpty())
        assertEquals(setOf("Inasistencia a votación"), plan.motivosSinRegla)
    }

    @Test
    fun reconoceElMotivoSinTildesNiMayusculas() {
        val reglasSinTilde = listOf(regla("r-v", "INASISTENCIA A VOTACION", 10.0, "2025-01-01"))
        val plan = generar("e1", listOf(asistencia("a1", tipo = "VOTACION", estado = "FALTA")), emptyList(), reglasSinTilde)

        assertEquals("r-v", plan.crear.single().reglaId)
    }

    // --- Cambios de estado ---------------------------------------------------------------

    @Test
    fun faltaQuePasaAAsisteBorraLaMultaSinAbonos() {
        val plan = generar(
            "e1", listOf(asistencia("a1", estado = "ASISTE")),
            listOf(multa("m1", "r-asamblea", "a1")), reglas
        )

        assertEquals(listOf("m1"), plan.borrar)
        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun faltaQuePasaAAsisteConservaLaMultaConAbonos() {
        val plan = generar(
            "e1", listOf(asistencia("a1", estado = "ASISTE")),
            listOf(multa("m1", "r-asamblea", "a1", abonos = true)), reglas
        )

        assertTrue(plan.borrar.isEmpty())
        assertEquals(listOf("m1"), plan.conservadasConAbonos)
    }

    @Test
    fun faltaQuePasaAJustificadoBorraLaMultaSinAbonos() {
        val plan = generar(
            "e1", listOf(asistencia("a1", estado = "JUSTIFICADO")),
            listOf(multa("m1", "r-asamblea", "a1")), reglas
        )

        assertEquals(listOf("m1"), plan.borrar)
    }

    @Test
    fun faltaQuePasaAAtrasoBorraLaMultaYElAtrasoCuentaParaElReiterado() {
        val previos = (1 until ATRASOS_PARA_MULTA).map { atraso(it) }
        val actual = asistencia("a-actual", evento = "e-actual", fecha = "2026-06-01T09:00:00", estado = "ATRASO")
        val plan = generar(
            "e-actual", previos + actual,
            listOf(multa("m-falta", "r-asamblea", "a-actual")), reglas
        )

        assertEquals(listOf("m-falta"), plan.borrar)
        val nueva = plan.crear.single()
        assertEquals("r-atraso", nueva.reglaId)
        assertEquals("a-actual", nueva.asistenciaId)
    }

    @Test
    fun noTocaMultasQueNoSonAutomaticas() {
        val plan = generar(
            "e1", listOf(asistencia("a1", estado = "ASISTE")),
            listOf(
                multa("m-comision", "r-comision", "a1"),
                multa("m-manual", "r-asamblea", asistencia = null)
            ),
            reglas
        )

        assertTrue(plan.borrar.isEmpty())
        assertTrue(plan.conservadasConAbonos.isEmpty())
    }

    // --- Atraso reiterado ----------------------------------------------------------------

    @Test
    fun antesDeCompletarLosAtrasosNoGeneraMulta() {
        val atrasos = (1 until ATRASOS_PARA_MULTA).map { atraso(it) }
        val plan = generar("e${ATRASOS_PARA_MULTA - 1}", atrasos, emptyList(), reglas)

        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun alCompletarLosAtrasosGeneraMultaEnLaAsistenciaQueCompletaLaCuenta() {
        val atrasos = (1..ATRASOS_PARA_MULTA).map { atraso(it) }
        val plan = generar("e$ATRASOS_PARA_MULTA", atrasos, emptyList(), reglas)

        val multa = plan.crear.single()
        assertEquals("r-atraso", multa.reglaId)
        assertEquals("a$ATRASOS_PARA_MULTA", multa.asistenciaId)
        assertEquals(5.0, multa.importeAplicado, 0.0)
        assertEquals(atrasos.last().eventoFecha.take(10), multa.fechaEmision)
    }

    @Test
    fun cuentaLosAtrasosDesdeLaUltimaMultaDeAtraso() {
        val atrasos = (1 until 2 * ATRASOS_PARA_MULTA).map { atraso(it) }
        val multaAnterior = multa("m1", "r-atraso", "a$ATRASOS_PARA_MULTA")
        val sinCompletar = generar("e${2 * ATRASOS_PARA_MULTA - 1}", atrasos, listOf(multaAnterior), reglas)

        val completos = atrasos + atraso(2 * ATRASOS_PARA_MULTA)
        val alCompletar = generar("e${2 * ATRASOS_PARA_MULTA}", completos, listOf(multaAnterior), reglas)

        assertTrue(sinCompletar.crear.isEmpty())
        assertEquals("a${2 * ATRASOS_PARA_MULTA}", alCompletar.crear.single().asistenciaId)
    }

    @Test
    fun variosBloquesDeAtrasosSinMultaGeneranUnaMultaPorBloque() {
        val atrasos = (1..2 * ATRASOS_PARA_MULTA).map { atraso(it) }
        val plan = generar("e${2 * ATRASOS_PARA_MULTA}", atrasos, emptyList(), reglas)

        assertEquals(
            listOf("a$ATRASOS_PARA_MULTA", "a${2 * ATRASOS_PARA_MULTA}"),
            plan.crear.map { it.asistenciaId }
        )
    }

    @Test
    fun unaMultaDeAtrasoSinAsistenciaCuentaDesdeSuFechaDeEmision() {
        val atrasos = (1..ATRASOS_PARA_MULTA).map { atraso(it) }
        val manual = multa("m-manual", "r-atraso", asistencia = null, fechaEmision = atrasos.last().eventoFecha.take(10))
        val plan = generar("e$ATRASOS_PARA_MULTA", atrasos, listOf(manual), reglas)

        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun justificarElAtrasoQueCompletoLaCuentaBorraSuMulta() {
        val atrasos = (1 until ATRASOS_PARA_MULTA).map { atraso(it) } +
            atraso(ATRASOS_PARA_MULTA).copy(estado = "JUSTIFICADO")
        val plan = generar("e$ATRASOS_PARA_MULTA", atrasos, listOf(multa("m1", "r-atraso", "a$ATRASOS_PARA_MULTA")), reglas)

        assertEquals(listOf("m1"), plan.borrar)
        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun losAtrasosSeCuentanPorComunero() {
        val asistencias = (1 until ATRASOS_PARA_MULTA).map { atraso(it, comunero = "c1") } +
            atraso(ATRASOS_PARA_MULTA, comunero = "c2")
        val plan = generar("e$ATRASOS_PARA_MULTA", asistencias, emptyList(), reglas)

        assertTrue(plan.crear.isEmpty())
    }

    // --- Recalcular al cambiar tipo o fecha del evento -----------------------------------

    @Test
    fun cambiarMingaAReunionBorraMultasSinAbonosYConservaLasConAbonos() {
        val plan = generar(
            "e1",
            listOf(
                asistencia("a1", tipo = "REUNION", estado = "FALTA", comunero = "c1"),
                asistencia("a2", tipo = "REUNION", estado = "FALTA", comunero = "c2")
            ),
            listOf(
                multa("m1", "r-minga-15", "a1", comunero = "c1"),
                multa("m2", "r-minga-15", "a2", comunero = "c2", abonos = true)
            ),
            reglas,
            recalcularEvento = true
        )

        assertEquals(listOf("m1"), plan.borrar)
        assertEquals(listOf("m2"), plan.conservadasConAbonos)
        assertTrue(plan.crear.isEmpty())
    }

    @Test
    fun cambiarLaFechaRegeneraLaMultaConLaReglaVigenteNueva() {
        val plan = generar(
            "e1",
            listOf(asistencia("a1", fecha = "2026-04-05T08:00:00", tipo = "MINGA", estado = "FALTA")),
            listOf(multa("m1", "r-minga-10", "a1")),
            reglas,
            recalcularEvento = true
        )

        assertEquals(listOf("m1"), plan.borrar)
        val nueva = plan.crear.single()
        assertEquals("r-minga-15", nueva.reglaId)
        assertEquals(15.0, nueva.importeAplicado, 0.0)
        assertEquals("2026-04-05", nueva.fechaEmision)
    }

    @Test
    fun alRecalcularNoTocaNiDuplicaLaMultaConAbonosQueSigueCorrespondiendo() {
        val plan = generar(
            "e1",
            listOf(asistencia("a1", tipo = "MINGA", estado = "FALTA")),
            listOf(multa("m1", "r-minga-15", "a1", abonos = true)),
            reglas,
            recalcularEvento = true
        )

        assertTrue(plan.borrar.isEmpty())
        assertTrue(plan.crear.isEmpty())
        assertTrue(plan.conservadasConAbonos.isEmpty())
    }

    @Test
    fun multasAfectadasCuentaLasAutomaticasDelEventoConYSinAbonos() {
        val afectadas = generar.multasAfectadas(
            "e1",
            listOf(
                asistencia("a1", estado = "FALTA", comunero = "c1"),
                asistencia("a2", estado = "FALTA", comunero = "c2"),
                asistencia("a0", evento = "e0", fecha = "2026-01-10T09:00:00", estado = "FALTA", comunero = "c1")
            ),
            listOf(
                multa("m1", "r-asamblea", "a1", comunero = "c1"),
                multa("m2", "r-asamblea", "a2", comunero = "c2", abonos = true),
                multa("m0", "r-asamblea", "a0", comunero = "c1"),
                multa("m-comision", "r-comision", "a1", comunero = "c1")
            ),
            reglas
        )

        assertEquals(1, afectadas.sinAbonos)
        assertEquals(1, afectadas.conAbonos)
    }

    // --- Datos de prueba -----------------------------------------------------------------

    private fun regla(id: String, motivo: String, valor: Double, desde: String, hasta: String? = null) =
        ReglaParaMulta(id, motivo, valor, desde, hasta)

    private fun asistencia(
        id: String,
        evento: String = "e1",
        fecha: String = "2026-05-10T09:00:00",
        tipo: String = "ASAMBLEA",
        estado: String,
        comunero: String = "c1"
    ) = AsistenciaParaMulta(id, comunero, evento, fecha, tipo, estado)

    /** Atraso número [n] en el evento "e[n]", un día después del anterior. */
    private fun atraso(n: Int, tipo: String = "ASAMBLEA", comunero: String = "c1") = asistencia(
        id = if (comunero == "c1") "a$n" else "a$n-$comunero",
        evento = "e$n",
        fecha = LocalDate.of(2026, 1, 1).plusDays(n.toLong()).toString() + "T09:00:00",
        tipo = tipo,
        estado = "ATRASO",
        comunero = comunero
    )

    private fun multa(
        id: String,
        regla: String,
        asistencia: String?,
        comunero: String = "c1",
        fechaEmision: String = "2026-05-10",
        abonos: Boolean = false
    ) = MultaParaRevisar(id, comunero, regla, asistencia, fechaEmision, abonos)
}
