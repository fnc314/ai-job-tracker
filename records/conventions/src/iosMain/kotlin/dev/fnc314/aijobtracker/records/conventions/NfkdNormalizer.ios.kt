package dev.fnc314.aijobtracker.records.conventions

private const val ASCII_UPPER_BOUND: Int = 128

/**
 * Filters [text] to ASCII code points on Apple/Native targets.
 *
 * @param text Raw input string.
 * @return ASCII-only string.
 */
public actual fun normalizeNfkdAscii(text: String): String = text.filter { c -> c.code < ASCII_UPPER_BOUND }
