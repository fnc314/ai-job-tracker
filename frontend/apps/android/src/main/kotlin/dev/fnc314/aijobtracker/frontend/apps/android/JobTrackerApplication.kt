package dev.fnc314.aijobtracker.frontend.apps.android

import android.app.Application
import androidx.compose.runtime.Composer
import androidx.compose.runtime.tooling.ComposeStackTraceMode
import com.google.firebase.FirebaseApp
import com.waqas028.kmpinspector.Inspector
import com.waqas028.kmpinspector.KmpInspector
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory

/** Initializes Android application services and the KMP Inspector. */
public class JobTrackerApplication : Application() {

  /** Initializes the application process, Koin dependencies, and Inspector integrations. */
  override fun onCreate() {
    super.onCreate()
    Composer.setDiagnosticStackTraceMode(ComposeStackTraceMode.Auto)
    ApplicationContextHolder.application = this
    if (FirebaseApp.getApps(this).isEmpty()) {
      FirebaseApp.initializeApp(this)
    }
    initApp {
      androidContext(this@JobTrackerApplication)
      workManagerFactory()
    }
    KmpInspector.install(this)
    Inspector.redactHeaders(setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie"))
  }
}
