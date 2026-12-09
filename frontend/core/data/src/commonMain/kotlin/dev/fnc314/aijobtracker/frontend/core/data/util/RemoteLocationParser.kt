package dev.fnc314.aijobtracker.frontend.core.data.util

/**
 * Formats Firestore `location` fields into a human-readable display string.
 *
 * Canonical `applications` documents store `location` as a structured map matching
 * `tracker.schema.json` (`city`, `region`, `country`, `roleLocation`, `relocation`, `superCommuter`),
 * while legacy documents may store a plain string or `{ "raw": "..." }`.
 */
public object RemoteLocationParser {

  /**
   * Extracts a concise display string from a Firestore `location` field value.
   *
   * @param rawValue Raw field value from [dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord.fields].
   * @return Non-blank formatted display string, or `null` if no location data is present.
   */
  public fun formatDisplayString(rawValue: Any?): String? = when (rawValue) {
    is String -> rawValue.trim().takeIf { it.isNotBlank() }
    is Map<*, *> -> formatMap(rawValue)
    else -> null
  }

  private fun formatMap(map: Map<*, *>): String? {
    val city = (map["city"] as? String)?.trim()?.takeIf { it.isNotBlank() }
    val region = (map["region"] as? String)?.trim()?.takeIf { it.isNotBlank() }
    val country = (map["country"] as? String)?.trim()?.takeIf { it.isNotBlank() }
    val raw = (map["raw"] as? String)?.trim()?.takeIf { it.isNotBlank() }
    val roleLocation = (map["roleLocation"] as? String)?.trim()?.takeIf { it.isNotBlank() }

    val place = listOfNotNull(city, region, country)
      .distinct()
      .joinToString(", ")
      .ifBlank { raw.orEmpty() }

    val formattedMode = formatRoleLocation(roleLocation)
    val shouldAppendMode =
      place.isNotBlank() && formattedMode != null && !place.contains(formattedMode, ignoreCase = true)
    return when {
      shouldAppendMode -> "$place ($formattedMode)"
      place.isNotBlank() -> place
      formattedMode != null -> formattedMode
      else -> null
    }
  }

  private fun formatRoleLocation(value: String?): String? = when (value?.uppercase()) {
    "REMOTE" -> "Remote"
    "HYBRID" -> "Hybrid"
    "ONSITE" -> "Onsite"
    else -> null
  }
}
