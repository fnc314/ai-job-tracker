package dev.fnc314.aijobtracker.backend.ranking

/**
 * Extracts structured [JobInfo] (`company`, `role`, `location`) from raw job posting text.
 *
 * Prioritizes explicit labeled headers (`Title:`, `Role:`, `Company:`, `Location:`) over
 * heuristic `"Role at Company"` / `"Company - Role"` splitting so hyphenated job titles such as
 * `"Software Engineer II (Mobile Developer - Android/Kotlin) - Remote"` are never mangled or
 * allowed to shadow an explicit `Company:` header.
 */
internal object JobInfoExtractor {
  private const val HEADER_SCAN_LINE_LIMIT: Int = 10
  private const val MAX_HEURISTIC_LINE_LENGTH: Int = 120

  private val NON_ROLE_HEADER_PREFIXES: List<String> = listOf(
    "company:",
    "location:",
    "url:",
    "employment:",
    "description:",
    "salary:",
    "company sector:",
  )

  private val WORK_MODE_SUFFIXES: Set<String> = setOf(
    "remote",
    "hybrid",
    "onsite",
    "on-site",
    "us",
    "usa",
    "united states",
  )

  /** Extracts structured [JobInfo] from header lines and heuristics in raw posting [text]. */
  internal fun extract(text: String): JobInfo {
    val lines = text.trim().split("\n")
      .take(HEADER_SCAN_LINE_LIMIT)
      .map { it.trim() }
      .filter { it.isNotEmpty() }

    if (lines.isEmpty()) {
      return JobInfo()
    }

    val labeled = extractLabeledHeaders(lines)
    val merged = fillMissingWithHeuristics(lines, labeled)
    val finalRole = if (merged.role.isEmpty() && merged.company.isNotEmpty()) {
      lines.firstOrNull { !isLabeledLine(it) }.orEmpty()
    } else {
      merged.role
    }
    return merged.copy(role = finalRole)
  }

  private fun extractLabeledHeaders(lines: List<String>): JobInfo {
    var company = ""
    var role = ""
    var location = ""
    for (line in lines) {
      val parsed = parseLabeledLine(line)
      company = company.ifEmpty { parsed.company }
      role = role.ifEmpty { parsed.role }
      location = location.ifEmpty { parsed.location }
    }
    return JobInfo(company = company, role = role, location = location)
  }

  private fun fillMissingWithHeuristics(lines: List<String>, labeled: JobInfo): JobInfo {
    if (labeled.company.isNotEmpty() && labeled.role.isNotEmpty()) {
      return labeled
    }
    val candidate = lines
      .asSequence()
      .filter { !isLabeledLine(it) && it.length <= MAX_HEURISTIC_LINE_LENGTH }
      .mapNotNull { parseHeuristicRoleCompany(it, hasExplicitCompany = labeled.company.isNotEmpty()) }
      .firstOrNull()
      ?: return labeled

    return labeled.copy(
      role = labeled.role.ifEmpty { candidate.first },
      company = labeled.company.ifEmpty { candidate.second },
    )
  }

  private fun parseLabeledLine(line: String): JobInfo = when {
    line.startsWith("Company:", ignoreCase = true) -> {
      JobInfo(company = line.substringAfter(":").trim())
    }

    line.startsWith("Location:", ignoreCase = true) -> {
      JobInfo(location = line.substringAfter(":").trim())
    }

    line.startsWith("Title:", ignoreCase = true) || line.startsWith("Role:", ignoreCase = true) -> {
      JobInfo(role = line.substringAfter(":").trim())
    }

    else -> {
      JobInfo()
    }
  }

  private fun isLabeledLine(line: String): Boolean {
    val lower = line.lowercase()
    return lower.startsWith("title:") ||
      lower.startsWith("role:") ||
      NON_ROLE_HEADER_PREFIXES.any { lower.startsWith(it) }
  }

  private fun parseHeuristicRoleCompany(line: String, hasExplicitCompany: Boolean): Pair<String, String>? {
    if (" at " in line && !line.startsWith("At ", ignoreCase = true)) {
      val parts = line.split(" at ", limit = 2)
      val candidateRole = parts[0].trim()
      val candidateCompany = parts[1].trim()
      if (candidateRole.isNotEmpty() && candidateCompany.isNotEmpty()) {
        return candidateRole to candidateCompany
      }
    }

    if (!hasExplicitCompany && " - " in line && '(' !in line) {
      val parts = line.split(" - ", limit = 2)
      val left = parts[0].trim()
      val right = parts[1].trim()
      if (left.isNotEmpty() && right.isNotEmpty() && right.lowercase() !in WORK_MODE_SUFFIXES) {
        return right to left
      }
    }

    return null
  }
}
