package com.example.proyectoquinche.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Montos del módulo de multas y pagos. Dentro del módulo todo se calcula en
 * centavos (Long) para no acumular errores de Double; Room y el JSON de
 * Supabase siguen usando Double y se convierten aquí.
 */
object Dinero {

    private val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")

    /** Dígitos enteros (máx. 7) y, opcionalmente, decimales con punto o coma. */
    private val FORMATO_ENTRADA = Regex("^\\d{1,7}([.,]\\d+)?$")

    fun aCentavos(valor: Double): Long = aCentavos(BigDecimal.valueOf(valor))

    fun aCentavos(valor: BigDecimal): Long =
        valor.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()

    fun aDecimal(centavos: Long): BigDecimal = BigDecimal.valueOf(centavos, 2)

    /**
     * Valor numeric tal como llega en el JSON de Supabase ("25", "22.5", "12.85").
     * Se lee como texto para no pasar por Double.
     */
    fun desdeNumeric(texto: String): Long = aCentavos(BigDecimal(texto.trim()))

    fun aDouble(centavos: Long): Double = aDecimal(centavos).toDouble()

    /**
     * Interpreta lo que escribe el usuario: "10", "10.5", "10,50" o "$ 10,50".
     * Devuelve null si no es un número positivo bien escrito. No redondea:
     * la validación decide si sobran decimales.
     */
    fun parsear(texto: String): BigDecimal? {
        val limpio = texto.trim().removePrefix("$").replace(" ", "")
        if (!FORMATO_ENTRADA.matches(limpio)) return null
        return limpio.replace(',', '.').toBigDecimal()
    }

    /** "$ 10,00" */
    fun formato(centavos: Long): String = String.format(LOCALE_EC, "$ %,.2f", aDecimal(centavos))

    /** Valor para precargar un campo editable: 1000 → "10,00". */
    fun aTexto(centavos: Long): String = aDecimal(centavos).toPlainString().replace('.', ',')
}
