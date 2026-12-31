package dev.fnc314.aijobtracker.backend.skills.runtime

/**
 * Execution mode controlling whether a skill runs locally via its on-the-fly JAR, remotely via
 * `@backend`, or tries `@backend` first with transparent local fallback.
 */
public enum class SkillExecutionMode {
  LOCAL,
  AUTO,
  REMOTE,
  ;

  /**
   * Parsing utilities for [SkillExecutionMode].
   */
  public companion object {
    /**
     * Parses a CLI flag or environment variable value into a [SkillExecutionMode], defaulting to
     * [AUTO] when [raw] is null or blank.
     *
     * @param raw Optional mode string (`"local"`, `"auto"`, `"remote"`).
     * @return Matching [SkillExecutionMode].
     * @throws IllegalArgumentException if [raw] is non-blank and unrecognized.
     */
    public fun fromArg(raw: String?): SkillExecutionMode {
      val normalized = raw?.trim().orEmpty()
      if (normalized.isEmpty()) {
        return AUTO
      }
      return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
        ?: throw IllegalArgumentException(
          "Invalid execution mode '$raw'. Expected one of: local, auto, remote.",
        )
    }
  }
}
