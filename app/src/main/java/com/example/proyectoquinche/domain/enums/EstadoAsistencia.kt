package com.example.proyectoquinche.domain.enums

/** Valores de asistencia.estado en el esquema central. */
enum class EstadoAsistencia(val etiqueta: String) {
    ASISTE("Asiste"),
    ATRASO("Atraso"),
    FALTA("Falta"),
    JUSTIFICADO("Justificado");

    companion object {
        /** Devuelve null si el valor guardado no corresponde a ningún estado conocido. */
        fun from(value: String?): EstadoAsistencia? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}
