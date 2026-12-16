package dev.fnc314.aijobtracker.frontend.core.artifacts.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.factory.ArtifactFactory
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactStorage
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind
import dev.fnc314.aijobtracker.frontend.core.data.source.MapRemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.util.InstantParser
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/**
 * Implementation of [ArtifactsRepository] that queries Firestore directly
 * with an in-memory cache keyed by application ID.
 */
internal class ArtifactsRepositoryImpl(private val remoteDataSource: RemoteDataSource) : ArtifactsRepository {

  private val cache = mutableMapOf<String, List<TrackerArtifact>>()

  override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact> = withContext(Dispatchers.Default) {
    cache[applicationId]?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
    val collectionPath = "applications/$applicationId/artifacts"
    val records = remoteDataSource.getCollection(collectionPath)
    val artifacts = records.map {
      mapRecordToTrackerArtifact(it, applicationId)
    }
    if (artifacts.isNotEmpty()) {
      cache[applicationId] = artifacts
    }
    artifacts
  }

  override suspend fun getArtifact(applicationId: String, artifactId: String): TrackerArtifact? =
    withContext(Dispatchers.Default) {
      val cachedMatch = cache[applicationId]?.find { it.id == artifactId }
      if (cachedMatch != null) {
        AppLogger.d(TAG) { "getArtifact cache hit id=$artifactId file=${cachedMatch.filename}" }
        return@withContext cachedMatch
      }
      cache.remove(applicationId)
      val found = getArtifacts(applicationId).find { it.id == artifactId }
      AppLogger.d(TAG) {
        "getArtifact fetched app=$applicationId id=$artifactId found=${found != null} " +
          "storage=${found?.storage} ext=${found?.externalUrl} local=${found?.localPath}"
      }
      found
    }

  private companion object {
    private const val TAG = "AIJT:ArtifactsRepo"
  }

  private fun mapRecordToTrackerArtifact(record: RemoteRecord, fallbackApplicationId: String): TrackerArtifact {
    val mappedStorage = (record.fields["storage"] as? Map<*, *>)?.let { storageMap ->
      val bucket = storageMap["bucket"] as? String ?: ""
      val path = storageMap["path"] as? String ?: ""
      ArtifactStorage(bucket = bucket, path = path).takeIf { bucket.isNotBlank() && path.isNotBlank() }
    }
    val remoteUrl = record.getString("remoteUrl")
    val pdfRemoteUrl = record.getString("pdfRemoteUrl")
    val explicitExternalUrl = record.getString("externalUrl")
    val storage = mappedStorage
      ?: ArtifactFactory.parseStorageUrl(remoteUrl.orEmpty())
      ?: ArtifactFactory.parseStorageUrl(pdfRemoteUrl.orEmpty())
      ?: ArtifactFactory.parseStorageUrl(explicitExternalUrl.orEmpty())

    val createdAtRaw = record.fields["createdAt"] ?: record.fields["created_at"]
    val createdAt = InstantParser.parse(createdAtRaw).takeIf { it != Instant.DISTANT_PAST }

    return ArtifactFactory.createTrackerArtifact(
      id = record.getString("artifactId") ?: record.id,
      applicationId = record.getString("applicationId") ?: fallbackApplicationId,
      kind = TrackerArtifactKind.fromRemote(record.getString("kind")),
      filename = record.getString("filename") ?: record.id,
      contentType = record.getString("contentType"),
      size = record.getLong("size"),
      sha256 = record.getString("sha256"),
      storage = storage,
      localPath = record.getString("localPath") ?: record.getString("driveUrl"),
      content = record.getString("content"),
      externalUrl = explicitExternalUrl ?: remoteUrl ?: pdfRemoteUrl,
      createdAt = createdAt,
    )
  }
}
