package dev.fnc314.aijobtracker.frontend.cli.db

import com.google.cloud.firestore.Firestore
import com.google.firebase.FirebaseApp
import com.google.firebase.cloud.FirestoreClient
import dev.fnc314.aijobtracker.frontend.core.data.platform.RemotePlatform

internal object RemoteDataSourceProvider {
  internal val remote: Firestore by lazy {
    RemotePlatform.initialize()
    val app = FirebaseApp.getInstance()
    FirestoreClient.getFirestore(app)
  }

  internal fun isWritesAllowed(): Boolean = System.getenv("TRACKER_ALLOW_WRITES") == "1"

  internal fun assertWritesAllowed(action: String) {
    if (!isWritesAllowed()) {
      throw IllegalStateException("TRACKER_ALLOW_WRITES=1 is required to perform $action.")
    }
  }
}
