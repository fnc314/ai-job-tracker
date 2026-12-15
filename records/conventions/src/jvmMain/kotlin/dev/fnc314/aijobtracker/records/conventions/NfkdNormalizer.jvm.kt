package dev.fnc314.aijobtracker.records.conventions

import java.text.Normalizer

private const val ASCII_UPPER_BOUND: Int = 128

/**
 * Normalizes [text] using `java.text.Normalizer` (NFKD) and drops non-ASCII code points.
 *
 * @param text Raw input string.
 * @return ASCII-only normalized string.
 */
public actual fun normalizeNfkdAscii(text: String): String = Normalizer
  .normalize(text, Normalizer.Form.NFKD)
  .filter { c -> c.code < ASCII_UPPER_BOUND }
