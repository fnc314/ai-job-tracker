package dev.fnc314.aijobtracker.frontend.core.data.source

import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.time.Instant
import kotlin.time.TimeSource

private const val OPERATION_SOURCE_SERVER: String = "SERVER"
private const val OPERATION_SOURCE_CACHE_FALLBACK: String = "CACHE_FALLBACK"
private const val OPERATION_SOURCE_SNAPSHOT: String = "SNAPSHOT"
private const val REASON_OK: String = "OK"
private const val STATUS_OK: Int = 200
private const val REASON_NOT_FOUND: String = "Not Found"
private const val STATUS_NOT_FOUND: Int = 404
private const val ERROR_MESSAGE_FALLBACK: String = "Unknown Firestore error"

private fun Throwable.rethrowIfCancellation() {
  if (this is CancellationException) {
    throw this
  }
}

private class AndroidRemoteDataSource(private val firebase: FirebaseApp = FirebaseApp.getInstance()) :
  RemoteDataSource {
  private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(firebase)
  private val projectId: String =
    firebase.options.projectId?.takeIf { it.isNotBlank() } ?: RemoteOperationFormatter.DEFAULT_PROJECT_ID

  override fun observeCollection(collectionPath: String): Flow<List<RemoteRecord>> = callbackFlow {
    var lastEventAt = TimeSource.Monotonic.markNow()
    val listener = firestore.collection(collectionPath).addSnapshotListener { snapshot, error ->
      if (error != null) {
        val (statusCode, reasonPhrase) = RemoteOperationFormatter.mapErrorStatus(error)
        recordRemoteOperationTelemetry(
          RemoteOperationRecord(
            operation = RemoteOperationKind.OBSERVE_COLLECTION,
            projectId = projectId,
            path = collectionPath,
            source = OPERATION_SOURCE_SNAPSHOT,
            durationMillis = lastEventAt.elapsedNow().inWholeMilliseconds,
            statusCode = statusCode,
            reasonPhrase = reasonPhrase,
            errorText = error.message ?: error.toString(),
          ),
        )
        close(error)
        return@addSnapshotListener
      }
      val records = snapshot?.documents?.map { doc ->
        MapRemoteRecord(id = doc.id, fields = sanitizeFirestoreMap(doc.data ?: emptyMap()))
      } ?: emptyList()
      recordRemoteOperationTelemetry(
        RemoteOperationRecord(
          operation = RemoteOperationKind.OBSERVE_COLLECTION,
          projectId = projectId,
          path = collectionPath,
          source = OPERATION_SOURCE_SNAPSHOT,
          durationMillis = lastEventAt.elapsedNow().inWholeMilliseconds,
          statusCode = STATUS_OK,
          reasonPhrase = REASON_OK,
          responseSummaryJson = RemoteOperationFormatter.formatCollectionSummary(
            collectionPath = collectionPath,
            count = records.size,
            source = OPERATION_SOURCE_SNAPSHOT,
          ),
        ),
      )
      lastEventAt = TimeSource.Monotonic.markNow()
      trySend(records)
    }
    awaitClose { listener.remove() }
  }

  override suspend fun getCollection(collectionPath: String): List<RemoteRecord> {
    val startedAt = TimeSource.Monotonic.markNow()
    var source = OPERATION_SOURCE_SERVER
    val snapshotResult = runCatching {
      firestore.collection(collectionPath).get(Source.SERVER).await()
    }.recoverCatching { serverError ->
      serverError.rethrowIfCancellation()
      source = OPERATION_SOURCE_CACHE_FALLBACK
      firestore.collection(collectionPath).get().await()
    }
    val snapshot = snapshotResult.getOrElse { error ->
      error.rethrowIfCancellation()
      val (statusCode, reasonPhrase) = RemoteOperationFormatter.mapErrorStatus(error)
      recordRemoteOperationTelemetry(
        RemoteOperationRecord(
          operation = RemoteOperationKind.GET_COLLECTION,
          projectId = projectId,
          path = collectionPath,
          source = source,
          durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
          statusCode = statusCode,
          reasonPhrase = reasonPhrase,
          errorText = error.message ?: error.toString().ifBlank { ERROR_MESSAGE_FALLBACK },
        ),
      )
      throw error
    }
    val records = snapshot.documents.map { doc ->
      MapRemoteRecord(id = doc.id, fields = sanitizeFirestoreMap(doc.data ?: emptyMap()))
    }
    recordRemoteOperationTelemetry(
      RemoteOperationRecord(
        operation = RemoteOperationKind.GET_COLLECTION,
        projectId = projectId,
        path = collectionPath,
        source = source,
        durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
        statusCode = STATUS_OK,
        reasonPhrase = REASON_OK,
        responseSummaryJson = RemoteOperationFormatter.formatCollectionSummary(
          collectionPath = collectionPath,
          count = records.size,
          source = source,
        ),
      ),
    )
    return records
  }

  override suspend fun getDocument(collectionPath: String, documentId: String): RemoteRecord? {
    val path = "$collectionPath/$documentId"
    val startedAt = TimeSource.Monotonic.markNow()
    var source = OPERATION_SOURCE_SERVER
    val documentResult = runCatching {
      firestore.collection(collectionPath).document(documentId).get(Source.SERVER).await()
    }.recoverCatching { serverError ->
      serverError.rethrowIfCancellation()
      source = OPERATION_SOURCE_CACHE_FALLBACK
      firestore.collection(collectionPath).document(documentId).get().await()
    }
    val doc = documentResult.getOrElse { error ->
      error.rethrowIfCancellation()
      recordGetDocumentError(path, source, startedAt, error)
      throw error
    }
    val fields = if (doc.exists()) {
      sanitizeFirestoreMap(doc.data ?: emptyMap())
    } else {
      emptyMap()
    }
    val statusCode = if (doc.exists()) {
      STATUS_OK
    } else {
      STATUS_NOT_FOUND
    }
    val reasonPhrase = if (doc.exists()) {
      REASON_OK
    } else {
      REASON_NOT_FOUND
    }
    recordRemoteOperationTelemetry(
      RemoteOperationRecord(
        operation = RemoteOperationKind.GET_DOCUMENT,
        projectId = projectId,
        path = path,
        source = source,
        durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
        statusCode = statusCode,
        reasonPhrase = reasonPhrase,
        responseSummaryJson = RemoteOperationFormatter.formatDocumentSummary(
          path = path,
          exists = doc.exists(),
          fields = fields,
          source = source,
        ),
      ),
    )
    if (!doc.exists()) {
      return null
    }
    return MapRemoteRecord(id = doc.id, fields = fields)
  }

  private fun recordGetDocumentError(
    path: String,
    source: String,
    startedAt: TimeSource.Monotonic.ValueTimeMark,
    error: Throwable,
  ) {
    val (statusCode, reasonPhrase) = RemoteOperationFormatter.mapErrorStatus(error)
    recordRemoteOperationTelemetry(
      RemoteOperationRecord(
        operation = RemoteOperationKind.GET_DOCUMENT,
        projectId = projectId,
        path = path,
        source = source,
        durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
        statusCode = statusCode,
        reasonPhrase = reasonPhrase,
        errorText = error.message ?: error.toString().ifBlank { ERROR_MESSAGE_FALLBACK },
      ),
    )
  }

  override suspend fun setDocument(
    collectionPath: String,
    documentId: String,
    record: RemoteRecord,
  ): DataResult {
    val path = "$collectionPath/$documentId"
    val payload = RemoteOperationFormatter.formatFieldsPayload(record.fields)
    val startedAt = TimeSource.Monotonic.markNow()
    val result = runCatching {
      firestore.collection(collectionPath).document(documentId).set(record.fields).await()
    }
    return result.fold(
      onSuccess = {
        recordRemoteOperationTelemetry(
          RemoteOperationRecord(
            operation = RemoteOperationKind.SET_DOCUMENT,
            projectId = projectId,
            path = path,
            source = OPERATION_SOURCE_SERVER,
            durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
            statusCode = STATUS_OK,
            reasonPhrase = REASON_OK,
            requestPayloadJson = payload,
          ),
        )
        DataResult.Success
      },
      onFailure = { error ->
        error.rethrowIfCancellation()
        val (statusCode, reasonPhrase) = RemoteOperationFormatter.mapErrorStatus(error)
        recordRemoteOperationTelemetry(
          RemoteOperationRecord(
            operation = RemoteOperationKind.SET_DOCUMENT,
            projectId = projectId,
            path = path,
            source = OPERATION_SOURCE_SERVER,
            durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
            statusCode = statusCode,
            reasonPhrase = reasonPhrase,
            requestPayloadJson = payload,
            errorText = error.message ?: error.toString().ifBlank { ERROR_MESSAGE_FALLBACK },
          ),
        )
        DataResult.Failure(error)
      },
    )
  }

  override suspend fun updateDocument(
    collectionPath: String,
    documentId: String,
    record: RemoteRecord,
  ): DataResult {
    val path = "$collectionPath/$documentId"
    val payload = RemoteOperationFormatter.formatFieldsPayload(record.fields)
    val startedAt = TimeSource.Monotonic.markNow()
    val result = runCatching {
      firestore.collection(collectionPath).document(documentId).update(record.fields).await()
    }
    return result.fold(
      onSuccess = {
        recordRemoteOperationTelemetry(
          RemoteOperationRecord(
            operation = RemoteOperationKind.UPDATE_DOCUMENT,
            projectId = projectId,
            path = path,
            source = OPERATION_SOURCE_SERVER,
            durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
            statusCode = STATUS_OK,
            reasonPhrase = REASON_OK,
            requestPayloadJson = payload,
          ),
        )
        DataResult.Success
      },
      onFailure = { error ->
        error.rethrowIfCancellation()
        val (statusCode, reasonPhrase) = RemoteOperationFormatter.mapErrorStatus(error)
        recordRemoteOperationTelemetry(
          RemoteOperationRecord(
            operation = RemoteOperationKind.UPDATE_DOCUMENT,
            projectId = projectId,
            path = path,
            source = OPERATION_SOURCE_SERVER,
            durationMillis = startedAt.elapsedNow().inWholeMilliseconds,
            statusCode = statusCode,
            reasonPhrase = reasonPhrase,
            requestPayloadJson = payload,
            errorText = error.message ?: error.toString().ifBlank { ERROR_MESSAGE_FALLBACK },
          ),
        )
        DataResult.Failure(error)
      },
    )
  }
}

/**
 * Converts platform-specific Firestore values into multiplatform types so SDK classes never leak into common code.
 * `DocumentSnapshot.getData()` yields [Timestamp] for timestamp fields; read via [Timestamp.seconds] / [Timestamp.nanoseconds].
 */
private fun sanitizeFirestoreMap(map: Map<String, Any?>): Map<String, Any?> =
  map.mapValues { (_, value) -> sanitizeFirestoreValue(value) }

private fun sanitizeFirestoreValue(value: Any?): Any? = when (value) {
  is Timestamp -> Instant.fromEpochSeconds(value.seconds, value.nanoseconds.toLong())
  is Map<*, *> -> value.entries.associate { (k, v) -> k.toString() to sanitizeFirestoreValue(v) }
  is List<*> -> value.map { sanitizeFirestoreValue(it) }
  else -> value
}

public actual fun createRemoteDataSource(): RemoteDataSource = AndroidRemoteDataSource()
