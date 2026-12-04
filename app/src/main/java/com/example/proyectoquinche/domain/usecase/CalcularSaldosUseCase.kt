package com.example.proyectoquinche.domain.usecase

import com.example.proyectoquinche.domain.model.DeudaComunero
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.model.ResumenDeuda

/**
 * Calcula la deuda por comunero a partir de sus multas, en centavos.
 * Los saldos nunca se guardan: saldo = importe − abonado (0 si está cancelada
 * o pagada). No depende de Android ni de Room.
 */
class CalcularSaldosUseCase {

    operator fun invoke(multas: List<MultaResumen>): ResumenDeuda {
        val deudores = multas
            .groupBy { it.comuneroId }
            .mapNotNull { (comuneroId, delComunero) ->
                val deuda = delComunero.sumOf { it.saldo }
                if (deuda <= 0) return@mapNotNull null
                val primera = delComunero.first()
                DeudaComunero(
                    comuneroId = comuneroId,
                    nombres = primera.nombres,
                    apellidos = primera.apellidos,
                    codigoComunero = primera.codigoComunero,
                    deuda = deuda,
                    multasConSaldo = delComunero.count { it.saldo > 0 }
                )
            }
            .sortedWith(compareByDescending<DeudaComunero> { it.deuda }.thenBy { it.nombreCompleto.lowercase() })
        return ResumenDeuda(
            total = deudores.sumOf { it.deuda },
            deudores = deudores,
            multasConExcedente = multas.count { it.excedente > 0 }
        )
    }

    /** Deuda de un comunero en particular. */
    fun deudaDe(comuneroId: String, multas: List<MultaResumen>): Long =
        multas.filter { it.comuneroId == comuneroId }.sumOf { it.saldo }
}
