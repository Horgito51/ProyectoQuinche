package com.example.proyectoquinche.data.remote.mapper

import com.example.proyectoquinche.data.local.entity.AnulacionMultaEntity
import com.example.proyectoquinche.data.local.entity.AplicacionPagoMultaEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaDetalleEntity
import com.example.proyectoquinche.data.local.entity.PagoMultaEntity
import com.example.proyectoquinche.domain.enums.SyncStatus
import com.example.proyectoquinche.domain.model.Caja
import com.example.proyectoquinche.domain.model.Dinero
import org.json.JSONObject

/** Conversión entre filas JSON de Supabase y entidades Room del módulo de multas y pagos. */

fun JSONObject.toAnulacionMultaEntity() = AnulacionMultaEntity(
    anulacionId = getString("anulacion_id"),
    multaId = stringOrNull("multa_id"),
    asistenciaId = stringOrNull("asistencia_id"),
    esInasistencia = booleanOrNull("es_inasistencia"),
    motivo = getString("motivo"),
    fecha = fechaIso(getString("fecha")),
    registradoPor = getString("registrado_por"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("anulacion_id")
)

/** [AnulacionMultaEntity.revisionDescartada] es solo local y no se envía. */
fun AnulacionMultaEntity.toJson(): JSONObject = JSONObject()
    .put("anulacion_id", anulacionId)
    .put("multa_id", multaId.orJsonNull())
    .put("asistencia_id", asistenciaId.orJsonNull())
    .put("es_inasistencia", esInasistencia.orJsonNull())
    .put("motivo", motivo)
    .put("fecha", fecha)
    .put("registrado_por", registradoPor)

// --- Pagos: movimiento (tipo "Multa pagada") y aplicacion_pago_multa -------------

fun JSONObject.tipoMovimiento(): Int = getInt("tipo_movimiento_id")

fun JSONObject.toPagoMultaEntity() = PagoMultaEntity(
    movimientoId = getString("movimiento_id"),
    comuneroId = stringOrNull("comunero_id"),
    registradoPor = getString("registrado_por"),
    fecha = fechaIso(getString("fecha")),
    montoCentavos = Dinero.desdeNumeric(getString("monto")),
    concepto = getString("concepto"),
    syncStatus = SyncStatus.SYNCED,
    remoteId = getString("movimiento_id")
)

/** Fila de movimiento. El tipo siempre es [Caja.TIPO_MULTA_PAGADA]. */
fun PagoMultaEntity.toJson(): JSONObject = JSONObject()
    .put("movimiento_id", movimientoId)
    .put("tipo_movimiento_id", Caja.TIPO_MULTA_PAGADA)
    .put("comunero_id", comuneroId.orJsonNull())
    .put("registrado_por", registradoPor)
    .put("fecha", fecha)
    .put("monto", Dinero.aDecimal(montoCentavos))
    .put("concepto", concepto)

fun JSONObject.toPagoMultaDetalleEntity() = PagoMultaDetalleEntity(
    movimientoId = getString("movimiento_id"),
    multaId = getString("multa_id"),
    importeCentavos = Dinero.desdeNumeric(getString("importe_aplicado"))
)

/** Fila de aplicacion_pago_multa. */
fun PagoMultaDetalleEntity.toJson(): JSONObject = JSONObject()
    .put("movimiento_id", movimientoId)
    .put("multa_id", multaId)
    .put("importe_aplicado", Dinero.aDecimal(importeCentavos))

/** Copia para la tabla aplicacion_pago_multa del módulo de eventos (en Double). */
fun PagoMultaDetalleEntity.toEspejo() = AplicacionPagoMultaEntity(
    movimientoId = movimientoId,
    multaId = multaId,
    importeAplicado = Dinero.aDouble(importeCentavos)
)

/** "2026-11-23 16:10:00" o "2026-11-23T16:10:00.123" → "2026-11-23T16:10:00". */
internal fun fechaIso(valor: String): String = valor.replace(' ', 'T').take(19)
