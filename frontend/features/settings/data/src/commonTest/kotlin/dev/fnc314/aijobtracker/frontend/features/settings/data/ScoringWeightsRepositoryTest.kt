package dev.fnc314.aijobtracker.frontend.features.settings.data

import dev.fnc314.aijobtracker.frontend.core.data.model.DimensionWeights
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationScoringConfig
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationTiers
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.core.data.source.DataResult
import dev.fnc314.aijobtracker.frontend.core.data.source.MapRemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl.ScoringWeightsRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScoringWeightsRepositoryTest {
  internal class FakeRemoteDataSource : RemoteDataSource {
    val docs = mutableMapOf<String, RemoteRecord>()

    override fun observeCollection(collectionPath: String): Flow<List<RemoteRecord>> = flowOf(docs.values.toList())

    override suspend fun getCollection(collectionPath: String): List<RemoteRecord> = docs.values.toList()

    override suspend fun getDocument(
      collectionPath: String,
      documentId: String,
    ): RemoteRecord? = docs["$collectionPath/$documentId"]

    override suspend fun setDocument(
      collectionPath: String,
      documentId: String,
      record: RemoteRecord,
    ): DataResult {
      docs["$collectionPath/$documentId"] = record
      return DataResult.Success
    }

    override suspend fun updateDocument(
      collectionPath: String,
      documentId: String,
      record: RemoteRecord,
    ): DataResult {
      docs["$collectionPath/$documentId"] = record
      return DataResult.Success
    }
  }

  @Test
  fun refreshReturnsDefaultsWhenMetaDocumentMissing() =
    runTest {
      val remote = FakeRemoteDataSource()
      val repo = ScoringWeightsRepositoryImpl(remoteDataSource = remote, httpClient = null)

      val result = repo.refresh()
      assertTrue(result.isSuccess)
      assertEquals(ScoringWeights.DEFAULT, result.getOrThrow())
      assertEquals(ScoringWeights.DEFAULT, repo.scoringWeights.value)
    }

  @Test
  fun updateWeightsPersistsBucketedDocumentAndRefreshesCleanly() =
    runTest {
      val remote = FakeRemoteDataSource()
      val repo = ScoringWeightsRepositoryImpl(remoteDataSource = remote, httpClient = null)

      val updated =
        ScoringWeights(
          dimensions = DimensionWeights(technical = 0.40, experience = 0.25, behavioral = 0.15, career = 0.20),
          location =
            LocationScoringConfig(
              override = false,
              maxPenalty = 12,
              tiers =
                LocationTiers(
                  tier1 = listOf("remote", "pittsburgh", "denver"),
                ),
            ),
        )

      val saveResult = repo.updateWeights(updated)
      assertTrue(saveResult.isSuccess)
      val stored = remote.docs["meta/scoring-weights"] as? MapRemoteRecord
      assertEquals(15, stored?.fields?.get("schemaVersion"))
      assertTrue(stored?.fields?.get("weights") is Map<*, *>)

      val readerRepo = ScoringWeightsRepositoryImpl(remoteDataSource = remote, httpClient = null)
      val refreshed = readerRepo.refresh()
      assertTrue(refreshed.isSuccess)
      assertEquals(0.40, refreshed.getOrThrow().dimensions.technical)
      assertEquals(12, refreshed.getOrThrow().location.maxPenalty)
      assertTrue(
        "denver" in
          refreshed
            .getOrThrow()
            .location.tiers.tier1,
      )
    }

  @Test
  fun updateWeightsRejectsInvalidDimensionSum() =
    runTest {
      val remote = FakeRemoteDataSource()
      val repo = ScoringWeightsRepositoryImpl(remoteDataSource = remote, httpClient = null)

      val invalid =
        ScoringWeights(
          dimensions = DimensionWeights(technical = 0.90, experience = 0.50, behavioral = 0.10, career = 0.10),
        )

      val result = repo.updateWeights(invalid)
      assertTrue(result.isFailure)
      assertEquals(ScoringWeights.DEFAULT, repo.scoringWeights.value)
    }

  @Test
  fun resetToDefaultsRestoresDefaultBucketedWeights() =
    runTest {
      val remote = FakeRemoteDataSource()
      val repo = ScoringWeightsRepositoryImpl(remoteDataSource = remote, httpClient = null)

      val modified =
        ScoringWeights(
          location = LocationScoringConfig(override = true, maxPenalty = 5),
        )
      assertTrue(repo.updateWeights(modified).isSuccess)
      assertEquals(true, repo.scoringWeights.value.location.override)

      val reset = repo.resetToDefaults()
      assertTrue(reset.isSuccess)
      assertEquals(ScoringWeights.DEFAULT, repo.scoringWeights.value)
    }
}
