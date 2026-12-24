package dev.growbox.ppfd.model

import java.util.Locale

private val POLISH = Locale("pl", "PL")

/** [String.format] with the Polish decimal comma, whatever the phone's language is. */
fun formatPl(format: String, vararg args: Any?): String = String.format(POLISH, format, *args)

/** What was typed into a number field, with a comma or a dot. Null when it is not a number. */
fun parseDecimal(input: String): Double? = input.trim().replace(',', '.').toDoubleOrNull()
