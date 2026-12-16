package dev.fnc314.aijobtracker.frontend.cli.db

import com.google.cloud.firestore.Firestore
import com.google.firebase.FirebaseApp
import com.google.firebase.cloud.FirestoreClient
import dev.fnc314.aijobtracker.frontend.core.data.platform.RemotePlatform

/**
 * Lazily initializes and provides the shared remote Firestore handle and write-guard checks for CLI commands.
 */
internal object RemoteDataSourceProvider {
  /** Shared initialized Firestore client backed by [RemotePlatform]. */
  internal val remote: Firestore by lazy {
    RemotePlatform.initialize()
    val app = FirebaseApp.getInstance()
    FirestoreClient.getFirestore(app)
  }

  /** Returns whether destructive or mutating remote writes are enabled via `TRACKER_ALLOW_WRITES=1`. */
  internal fun isWritesAllowed(): Boolean = System.getenv("TRACKER_ALLOW_WRITES") == "1"

  /** Throws an [IllegalStateException] unless remote writes are enabled for [action]. */
  internal fun assertWritesAllowed(action: String) {
    if (!isWritesAllowed()) {
      throw IllegalStateException("TRACKER_ALLOW_WRITES=1 is required to perform $action.")
    }
  }
}
