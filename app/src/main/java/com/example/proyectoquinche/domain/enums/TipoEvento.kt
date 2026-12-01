package com.example.proyectoquinche.domain.enums

/** Valores de evento.tipo en el esquema central. */
enum class TipoEvento(val etiqueta: String) {
    ASAMBLEA("Asamblea"),
    MINGA("Minga"),
    VOTACION("Votación"),
    REUNION("Reunión"),
    COMUNICADO("Comunicado");

    companion object {
        /** Devuelve null si el valor guardado no corresponde a ningún tipo conocido. */
        fun from(value: String?): TipoEvento? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}
