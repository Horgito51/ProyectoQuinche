package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.Dinero
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaValidada
import com.example.proyectoquinche.domain.model.ReglaOpcion
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

sealed interface ResultadoValidacionMulta {
    data class Valida(val multa: MultaValidada) : ResultadoValidacionMulta
    data class Invalida(val errores: Map<CampoMulta, String>) : ResultadoValidacionMulta
}

/**
 * Valida el formulario de multa manual. No depende de Android ni de Room.
 *
 * - Comunero obligatorio y activo.
 * - Fecha de emisión válida y no futura.
 * - Motivo obligatorio, no automático y vigente en la fecha de emisión.
 * - Importe mayor a 0 con máximo 2 decimales.
 */
class ValidarMultaUseCase(
    private val hoy: () -> LocalDate = { LocalDate.now() }
) {

    operator fun invoke(
        form: MultaForm,
        reglas: List<ReglaOpcion>,
        comunerosActivos: Set<String>
    ): ResultadoValidacionMulta {
        val errores = mutableMapOf<CampoMulta, String>()

        when {
            form.comuneroId.isNullOrBlank() -> errores[CampoMulta.COMUNERO] = "Seleccione el comunero"
            form.comuneroId !in comunerosActivos -> errores[CampoMulta.COMUNERO] = "El comunero no está activo"
        }

        val fecha = parsearFecha(form.fechaEmision)
        when {
            form.fechaEmision.isBlank() -> errores[CampoMulta.FECHA] = "Seleccione la fecha"
            fecha == null -> errores[CampoMulta.FECHA] = "La fecha no es válida"
            fecha.isAfter(hoy()) -> errores[CampoMulta.FECHA] = "La fecha no puede ser futura"
        }

        val regla = reglas.firstOrNull { it.reglaId == form.reglaId }
        when {
            form.reglaId.isNullOrBlank() -> errores[CampoMulta.REGLA] = "Seleccione el motivo"
            regla == null || regla.esAutomatica ->
                errores[CampoMulta.REGLA] = "Este motivo no se puede registrar manualmente"
            fecha != null && !regla.vigenteEn(fecha.toString()) ->
                errores[CampoMulta.REGLA] = "El motivo no está vigente en la fecha seleccionada"
        }

        val importe = Dinero.parsear(form.importe)
        when {
            form.importe.isBlank() -> errores[CampoMulta.IMPORTE] = "Ingrese el importe"
            importe == null -> errores[CampoMulta.IMPORTE] = "El importe no es válido"
            importe.signum() <= 0 -> errores[CampoMulta.IMPORTE] = "El importe debe ser mayor a 0"
            importe.stripTrailingZeros().scale() > 2 -> errores[CampoMulta.IMPORTE] = "Use máximo 2 decimales"
        }

        if (errores.isNotEmpty()) return ResultadoValidacionMulta.Invalida(errores)

        return ResultadoValidacionMulta.Valida(
            MultaValidada(
                comuneroId = requireNotNull(form.comuneroId),
                reglaId = requireNotNull(regla).reglaId,
                fechaEmision = requireNotNull(fecha).toString(),
                importeCentavos = Dinero.aCentavos(requireNotNull<BigDecimal>(importe))
            )
        )
    }

    private fun parsearFecha(valor: String): LocalDate? = try {
        LocalDate.parse(valor.trim())
    } catch (e: DateTimeParseException) {
        null
    }
}
