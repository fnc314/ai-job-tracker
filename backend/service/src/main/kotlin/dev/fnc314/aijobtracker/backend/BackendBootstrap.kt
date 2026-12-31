package dev.fnc314.aijobtracker.backend

import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.firestore.Firestore
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseOptions
import com.google.firebase.cloud.FirestoreClient
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Manages Firebase application initialization and Firestore client access.
 */
internal object BackendBootstrap {
  private var initialized: Boolean = false

  /** Lazily initialized Firestore database client bound to the default Firebase app. */
  internal val remoteDatabase: Firestore by lazy {
    initFirebase()
    FirestoreClient.getFirestore(FirebaseApp.getInstance())
  }

  /** Initializes the default [FirebaseApp] once using discovered GCP credentials and project ID. */
  internal fun initFirebase() {
    if (initialized) {
      return
    }
    try {
      val credentials = resolveCredentials()
        .createScoped(listOf("https://www.googleapis.com/auth/cloud-platform"))
      val projectId = System.getenv("TRACKER_PROJECT")
        ?: System.getenv("REMOTE_GCP_PROJECT")
        ?: System.getenv("GOOGLE_CLOUD_PROJECT")
        ?: "dev-fnc314-ai-job-tracker"

      val options = FirebaseOptions.builder()
        .setCredentials(credentials)
        .setProjectId(projectId)
        .build()

      if (FirebaseApp.getApps().none { it.name == FirebaseApp.DEFAULT_APP_NAME }) {
        FirebaseApp.initializeApp(options)
      }
      initialized = true
    } catch (e: IOException) {
      println("Warning: Firebase initialization in BackendService: ${e.message}")
    } catch (e: FirebaseException) {
      println("Warning: Firebase initialization in BackendService: ${e.message}")
    } catch (e: IllegalStateException) {
      println("Warning: Firebase initialization in BackendService: ${e.message}")
    } catch (e: IllegalArgumentException) {
      println("Warning: Firebase initialization in BackendService: ${e.message}")
    } catch (e: SecurityException) {
      println("Warning: Firebase initialization in BackendService: ${e.message}")
    }
  }

  private fun resolveCredentials(): GoogleCredentials {
    val candidateFiles = listOfNotNull(
      System.getenv("TRACKER_SA_KEY")?.takeIf { it.isNotBlank() }?.let(::File),
      File(System.getProperty("user.home"), ".config/ai-job-tracker/sa.json"),
      File(System.getProperty("user.home"), ".config/job-tracker/sa.json"),
      System.getenv("GOOGLE_APPLICATION_CREDENTIALS")?.takeIf { it.isNotBlank() }?.let(::File),
    )
    val existingFile = candidateFiles.firstOrNull { it.exists() }
    return if (existingFile != null) {
      FileInputStream(existingFile).use { GoogleCredentials.fromStream(it) }
    } else {
      GoogleCredentials.getApplicationDefault()
    }
  }
}
