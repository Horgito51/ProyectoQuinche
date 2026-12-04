package com.example.proyectoquinche.domain.repository

import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.model.ReglaOpcion
import kotlinx.coroutines.flow.Flow

interface MultaRepository {

    /** Todas las multas (automáticas y manuales), de la más reciente a la más antigua. */
    fun observeMultas(): Flow<List<MultaResumen>>

    fun observeMulta(multaId: String): Flow<MultaDetalle?>

    /** Reglas que se pueden usar en una multa manual (excluye las automáticas). */
    suspend fun reglasParaManual(): List<ReglaOpcion>

    /**
     * Valida y guarda una multa manual en Room (PENDING) y agenda la sincronización.
     * Solo si el rol del usuario puede editar el módulo de multas.
     */
    suspend fun guardarManual(form: MultaForm): GuardarMultaResult
}

sealed interface GuardarMultaResult {
    data class Guardada(val multaId: String) : GuardarMultaResult
    data class Invalida(val errores: Map<CampoMulta, String>) : GuardarMultaResult
    data class NoPermitido(val motivo: String) : GuardarMultaResult
}
