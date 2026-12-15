package dev.fnc314.aijobtracker.records.conventions

/**
 * Normalizes [text] using Unicode NFKD decomposition and strips non-ASCII code points.
 *
 * @param text Raw input string.
 * @return ASCII-only normalized string.
 */
public expect fun normalizeNfkdAscii(text: String): String
