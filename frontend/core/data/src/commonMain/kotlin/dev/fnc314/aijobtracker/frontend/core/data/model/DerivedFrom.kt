package dev.fnc314.aijobtracker.frontend.core.data.model

/**
 * Originating source mechanism from which an event, timestamp, or status transition was derived.
 *
 * Implemented as a sealed interface hierarchy supporting Swift-style associated values:
 * [Known] encapsulates canonical provenance types, while [Unrecognized] captures unexpected strings.
 */
public sealed interface DerivedFrom : WireContract {

  /** Returns the display name. */
  public fun displayName(): String = displayName

  /** Returns the raw Firestore storage string. */
  public fun toRemote(): String = wireKey

  /**
   * Closed vocabulary of known provenance mechanisms.
   */
  public enum class Known(
    override val displayName: String,
    override val wireKey: String,
    public val legacyValue: String = "",
    override val wireTag: Int = -1,
  ) : DerivedFrom {
    /** Fallback when source provenance is unknown. */
    UNSPECIFIED(displayName = "Unspecified", wireKey = "UNSPECIFIED", legacyValue = "unspecified", wireTag = 0),

    /** Explicitly entered by the user via UI or CLI command. */
    MANUAL(displayName = "Manual", wireKey = "manual", legacyValue = "derived:manual", wireTag = 1),

    /** Inferred from freeform markdown notes via regular expressions. */
    NOTES_REGEX(
      displayName = "Notes Regex",
      wireKey = "notes-regex",
      legacyValue = "derived:notes-regex",
      wireTag = 2,
    ),

    /** Derived from automated Gmail message synchronization. */
    EMAIL(displayName = "Email", wireKey = "gmail", legacyValue = "derived:email", wireTag = 3),

    /** Imported from historical CSV dataset archives. */
    CSV_IMPORT(displayName = "CSV Import", wireKey = "csv-import", legacyValue = "derived:csv-import", wireTag = 4),
  }

  /**
   * Associated-value carrier for unmapped, future, or custom derivation strings.
   */
  public data class Unrecognized(override val wireKey: String) : DerivedFrom {
    override val displayName: String get() = "Unknown ($wireKey)"
  }

  /** Companion object providing lookup and shortcut accessors for [DerivedFrom]. */
  public companion object {
    /** Default fallback value for [DerivedFrom]. */
    public val DEFAULT: DerivedFrom = Known.UNSPECIFIED

    private val lookup: Map<String, Known> = Known.entries.toWireLookupMap { entry ->
      val aliases = mutableListOf<String>()
      if (entry.legacyValue.isNotEmpty()) {
        aliases.add(entry.legacyValue)
      }
      if (entry.wireKey == "gmail") {
        aliases.add("email")
      }
      aliases
    }

    /** Fallback when source provenance is unknown. */
    public val UNSPECIFIED: DerivedFrom = Known.UNSPECIFIED

    /** Explicitly entered by the user via UI or CLI command. */
    public val MANUAL: DerivedFrom = Known.MANUAL

    /** Inferred from freeform markdown notes via regular expressions. */
    public val NOTES_REGEX: DerivedFrom = Known.NOTES_REGEX

    /** Derived from automated Gmail message synchronization. */
    public val EMAIL: DerivedFrom = Known.EMAIL

    /** Imported from historical CSV dataset archives. */
    public val CSV_IMPORT: DerivedFrom = Known.CSV_IMPORT

    /** All canonical [DerivedFrom] entries. */
    public val entries: List<DerivedFrom> = Known.entries

    /**
     * Resolves a [DerivedFrom] instance from its raw wire key string.
     *
     * @param raw Raw wire key string from external storage or serialized payload.
     * @return Matching canonical entry, or an unrecognized fallback instance.
     */
    public fun fromWireKey(raw: String?): DerivedFrom {
      if (raw.isNullOrBlank()) {
        return DEFAULT
      }
      val cleaned = raw.trim().lowercase()
      return lookup[cleaned] ?: Unrecognized(raw)
    }

    /** Parses a wire representation into [DerivedFrom]. */
    public fun fromRemote(raw: String?): DerivedFrom = fromWireKey(raw)
  }
}
