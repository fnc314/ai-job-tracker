package dev.fnc314.aijobtracker.records.conventions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DocumentIdGeneratorAndSimilarityTest {
  @Test
  internal fun documentId_stripsRedundantCompanyPrefixFromRole() {
    assertEquals(
      "egen--senior-android-engineer",
      DocumentIdGenerator.documentId("Egen", "Senior Android Engineer (Kotlin)"),
    )
    assertEquals(
      "egen--senior-android-engineer",
      DocumentIdGenerator.documentId("Egen", "Egen Senior Android Engineer (Kotlin)"),
    )
    assertEquals(
      "egen--senior-android-engineer",
      DocumentIdGenerator.documentId("Egen", "Egen - Senior Android Engineer (Kotlin)"),
    )
  }

  @Test
  internal fun findSimilar_matchesCompanyPrefixedRoleAsDuplicate() {
    val existing = listOf(
      PostingSimilarity.Candidate(
        id = "egen--senior-android-engineer-kotlin",
        companyId = "egen",
        role = "Senior Android Engineer (Kotlin)",
        jobUrl = null,
        status = "RANKED",
      ),
    )

    val matches = PostingSimilarity.findSimilar(
      company = "Egen",
      role = "Egen Senior Android Engineer (Kotlin)",
      url = null,
      existing = existing,
    )

    assertEquals(1, matches.size)
    assertEquals("egen--senior-android-engineer-kotlin", matches.first().candidate.id)
    assertEquals(1.0, matches.first().score)
    assertTrue(matches.first().reason.isNotBlank())
  }
}
