package dev.fnc314.aijobtracker.frontend.core.data.source

import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.time.Instant

private class AndroidRemoteDataSource(private val firebase: FirebaseApp = FirebaseApp.getInstance()) :
  RemoteDataSource {
  private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(firebase)

  override fun observeCollection(collectionPath: String): Flow<List<RemoteRecord>> = callbackFlow {
    val listener = firestore.collection(collectionPath).addSnapshotListener { snapshot, error ->
      if (error != null) {
        close(error)
        return@addSnapshotListener
      }
      val records = snapshot?.documents?.map { doc ->
        MapRemoteRecord(id = doc.id, fields = sanitizeFirestoreMap(doc.data ?: emptyMap()))
      } ?: emptyList()
      trySend(records)
    }
    awaitClose { listener.remove() }
  }

  override suspend fun getCollection(collectionPath: String): List<RemoteRecord> {
    val snapshot = try {
      firestore.collection(collectionPath).get(Source.SERVER).await()
    } catch (_: Throwable) {
      firestore.collection(collectionPath).get().await()
    }
    return snapshot.documents.map { doc ->
      MapRemoteRecord(id = doc.id, fields = sanitizeFirestoreMap(doc.data ?: emptyMap()))
    }
  }

  override suspend fun getDocument(collectionPath: String, documentId: String): RemoteRecord? {
    val doc = try {
      firestore.collection(collectionPath).document(documentId).get(Source.SERVER).await()
    } catch (_: Throwable) {
      firestore.collection(collectionPath).document(documentId).get().await()
    }
    if (!doc.exists()) return null
    return MapRemoteRecord(id = doc.id, fields = sanitizeFirestoreMap(doc.data ?: emptyMap()))
  }

  override suspend fun setDocument(
    collectionPath: String,
    documentId: String,
    record: RemoteRecord,
  ): DataResult = try {
    firestore.collection(collectionPath).document(documentId).set(record.fields).await()
    DataResult.Success
  } catch (expected: Throwable) {
    DataResult.Failure(expected)
  }

  override suspend fun updateDocument(
    collectionPath: String,
    documentId: String,
    record: RemoteRecord,
  ): DataResult = try {
    firestore.collection(collectionPath).document(documentId).update(record.fields).await()
    DataResult.Success
  } catch (expected: Throwable) {
    DataResult.Failure(expected)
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
