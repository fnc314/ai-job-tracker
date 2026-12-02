package dev.fnc314.aijobtracker.frontend.cli.commands

import dev.fnc314.aijobtracker.backend.ranking.DimensionWeights
import dev.fnc314.aijobtracker.backend.ranking.LocationScoringConfig
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScoringWeightsLoaderTest {
  @Test
  fun `prefers CLI override over Firestore and JAR snapshot`() {
    val cliJson =
      ScoringWeights(
        dimensions = DimensionWeights(technical = 0.50, experience = 0.20, behavioral = 0.10, career = 0.20),
        location = LocationScoringConfig(maxPenalty = 5),
      ).toJson()

    val loaded =
      ScoringWeightsLoader.load(
        weightsJson = cliJson,
        ignoreLocation = true,
        offline = false,
        firestoreProvider = { ScoringWeights.DEFAULT },
        snapshotOpener = { error("Should not read snapshot when CLI override present") },
      )

    assertEquals(WeightsSource.CLI_OVERRIDE, loaded.source)
    assertEquals(0.50, loaded.weights.dimensions.technical)
    assertEquals(5, loaded.weights.location.maxPenalty)
    assertTrue(loaded.weights.location.override)
  }

  @Test
  fun `auto-loads from Firestore when online and present`() {
    val firestoreWeights =
      ScoringWeights(
        location = LocationScoringConfig(maxPenalty = 12),
      )

    val loaded =
      ScoringWeightsLoader.load(
        offline = false,
        firestoreProvider = { firestoreWeights },
        snapshotOpener = { null },
      )

    assertEquals(WeightsSource.FIRESTORE, loaded.source)
    assertEquals(12, loaded.weights.location.maxPenalty)
  }

  @Test
  fun `falls back to JAR snapshot when offline or Firestore unavailable`() {
    val snapshotWeights =
      ScoringWeights(
        dimensions = DimensionWeights(technical = 0.35, experience = 0.25, behavioral = 0.15, career = 0.25),
        location = LocationScoringConfig(maxPenalty = 9),
      )
    val recordJson = """{"schemaVersion":15,"updatedAt":"2026-12-01T00:00:00Z","weights":${snapshotWeights.toJson()}}"""

    val offlineLoaded =
      ScoringWeightsLoader.load(
        offline = true,
        firestoreProvider = { error("Should not touch Firestore when offline") },
        snapshotOpener = { ByteArrayInputStream(recordJson.toByteArray()) },
      )
    assertEquals(WeightsSource.JAR_SNAPSHOT, offlineLoaded.source)
    assertEquals(9, offlineLoaded.weights.location.maxPenalty)

    val fallbackLoaded =
      ScoringWeightsLoader.load(
        offline = false,
        firestoreProvider = { error("Network unavailable") },
        snapshotOpener = { ByteArrayInputStream(recordJson.toByteArray()) },
      )
    assertEquals(WeightsSource.JAR_SNAPSHOT, fallbackLoaded.source)
    assertEquals(0.35, fallbackLoaded.weights.dimensions.technical)
  }

  @Test
  fun `falls back to built-in default when both Firestore and snapshot missing`() {
    val loaded =
      ScoringWeightsLoader.load(
        offline = true,
        firestoreProvider = { null },
        snapshotOpener = { null },
      )

    assertEquals(WeightsSource.BUILTIN_DEFAULT, loaded.source)
    assertEquals(ScoringWeights.DEFAULT, loaded.weights)
  }
}
