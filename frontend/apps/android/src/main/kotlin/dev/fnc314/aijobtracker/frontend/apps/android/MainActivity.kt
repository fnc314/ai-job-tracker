package dev.fnc314.aijobtracker.frontend.apps.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.google.firebase.FirebaseApp
import dev.fnc314.aijobtracker.frontend.app.core.App
import dev.fnc314.aijobtracker.frontend.app.core.di.appModule
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformDeviceInfoProvider
import dev.fnc314.aijobtracker.frontend.core.data.source.NotificationRemoteDataSource
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication

/**
 * Primary Android activity hosting the Compose application and handling incoming notification intents.
 */
public class MainActivity : ComponentActivity() {

  private val platformDeviceInfoProvider: PlatformDeviceInfoProvider by inject()
  private val notificationRemoteDataSource: NotificationRemoteDataSource by inject()

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    ApplicationContextHolder.application = application
    if (FirebaseApp.getApps(this).isEmpty()) {
      FirebaseApp.initializeApp(this)
    }

    handleIncomingNotificationIntent(intent)

    setContent {
      App()
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIncomingNotificationIntent(intent)
  }

  private fun handleIncomingNotificationIntent(intent: Intent?) {
    if (intent == null) {
      return
    }
    val proposalId = intent.getStringExtra(JobTrackerFirebaseMessagingService.EXTRA_PROPOSAL_ID)
    val route = intent.getStringExtra(JobTrackerFirebaseMessagingService.EXTRA_NOTIFICATION_ROUTE)

    if (route != null || proposalId != null) {
      lifecycleScope.launch {
        val deviceInfo = platformDeviceInfoProvider.getDeviceInfo()
        notificationRemoteDataSource.sendHeartbeat(
          deviceInfo = deviceInfo,
          targetProposalId = proposalId,
        )
      }
    }
  }
}

/**
 * Android Studio preview for the root [App] composable with an isolated Koin context.
 */
@Preview
@Composable
public fun AppAndroidPreview() {
  val dispatcherOwner = rememberNavigationEventDispatcherOwner(parent = null)
  val previewKoinApp = remember {
    koinApplication {
      modules(appModule)
    }
  }
  KoinIsolatedContext(context = previewKoinApp) {
    CompositionLocalProvider(
      LocalNavigationEventDispatcherOwner provides dispatcherOwner,
    ) {
      App()
    }
  }
}
