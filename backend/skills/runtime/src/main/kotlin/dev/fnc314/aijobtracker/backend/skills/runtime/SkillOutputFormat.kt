package dev.fnc314.aijobtracker.backend.skills.runtime

/**
 * Supported output formats for skill CLI commands.
 */
public enum class SkillOutputFormat {
  JSON,
  TABLE,
  PLAIN,
  ;

  /**
   * Parsing utilities for [SkillOutputFormat].
   */
  public companion object {
    /**
     * Parses a CLI `--format` value into a [SkillOutputFormat], defaulting to [JSON].
     *
     * @param raw Optional format string (`"json"`, `"table"`, `"plain"`).
     * @return Matching [SkillOutputFormat].
     * @throws IllegalArgumentException if [raw] is non-blank and unrecognized.
     */
    public fun fromArg(raw: String?): SkillOutputFormat {
      val normalized = raw?.trim().orEmpty()
      if (normalized.isEmpty()) {
        return JSON
      }
      return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
        ?: throw IllegalArgumentException(
          "Invalid output format '$raw'. Expected one of: json, table, plain.",
        )
    }
  }
}
