package com.example.proyectoquinche.domain.repository

import com.example.proyectoquinche.domain.model.CampoMulta
import com.example.proyectoquinche.domain.model.MultaDetalle
import com.example.proyectoquinche.domain.model.MultaForm
import com.example.proyectoquinche.domain.model.MultaResumen
import com.example.proyectoquinche.domain.model.ReglaOpcion
import com.example.proyectoquinche.domain.model.ResumenDeuda
import com.example.proyectoquinche.domain.model.RevisionCancelacion
import kotlinx.coroutines.flow.Flow

interface MultaRepository {

    /** Todas las multas (automáticas y manuales), de la más reciente a la más antigua, con su cancelación. */
    fun observeMultas(): Flow<List<MultaResumen>>

    fun observeMulta(multaId: String): Flow<MultaDetalle?>

    /** Deuda total y deudores (solo multas vigentes; las canceladas no suman). */
    fun observeResumenDeuda(): Flow<ResumenDeuda>

    /** Cancelaciones de atraso reiterado que quedaron sin multa y tienen a qué aplicarse. */
    fun observeRevisiones(): Flow<List<RevisionCancelacion>>

    /** Reglas que se pueden usar en una multa manual (excluye las automáticas). */
    suspend fun reglasParaManual(): List<ReglaOpcion>

    /**
     * Valida y guarda una multa manual en Room (PENDING) y agenda la sincronización.
     * Solo si el rol del usuario puede editar el módulo de multas.
     */
    suspend fun guardarManual(form: MultaForm): GuardarMultaResult

    /** Cancela una multa vigente y sin abonos registrando una anulación con [motivo]. */
    suspend fun cancelar(multaId: String, motivo: String): CancelarMultaResult

    /** Mueve una anulación sin multa a otra multa vigente del mismo comunero. */
    suspend fun aplicarAnulacion(anulacionId: String, multaId: String): CancelarMultaResult

    /** Oculta el aviso de revisión en este dispositivo (no borra la anulación). */
    suspend fun descartarRevision(anulacionId: String)
}

sealed interface GuardarMultaResult {
    data class Guardada(val multaId: String) : GuardarMultaResult
    data class Invalida(val errores: Map<CampoMulta, String>) : GuardarMultaResult
    data class NoPermitido(val motivo: String) : GuardarMultaResult
}

sealed interface CancelarMultaResult {
    data object Cancelada : CancelarMultaResult
    /** Error en el motivo escrito. */
    data class Invalida(val mensaje: String) : CancelarMultaResult
    data class NoPermitido(val motivo: String) : CancelarMultaResult
}
