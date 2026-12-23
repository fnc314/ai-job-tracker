package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FirestoreException
import com.google.firebase.FirebaseException
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingException
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.Notification
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.records.TopLevelDestination
import dev.fnc314.aijobtracker.records.TrackerNotificationPayload
import java.time.Instant
import java.util.concurrent.ExecutionException

/**
 * Service orchestrating FCM push notification dispatch to registered user devices.
 */
public object NotificationDispatchService {
  /**
   * Dispatches a push notification to all active registered devices.
   *
   * @param payload The structured notification payload.
   * @return Count of successfully dispatched notifications.
   */
  public fun dispatch(payload: TrackerNotificationPayload): Int {
    val db = BackendService.remoteDatabase
    var successfulDispatches = 0

    try {
      val installations = db.collection("installations").get().get().documents
      for (installation in installations) {
        if (sendToInstallation(installation, payload)) {
          successfulDispatches++
        }
      }
    } catch (e: FirestoreException) {
      System.err.println("Error querying installations for FCM notification: ${e.message}")
    } catch (e: FirebaseException) {
      System.err.println("Error querying installations for FCM notification: ${e.message}")
    } catch (e: ExecutionException) {
      System.err.println("Error querying installations for FCM notification: ${e.message}")
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      System.err.println("Error querying installations for FCM notification: ${e.message}")
    }

    return successfulDispatches
  }

  private fun sendToInstallation(installation: DocumentSnapshot, payload: TrackerNotificationPayload): Boolean {
    val token = installation.getString("token")
    val status = installation.getString("status")
    val isActive = status == null || status == "DEVICE_REGISTRATION_STATUS_ACTIVE"
    if (token.isNullOrBlank() || !isActive) {
      return false
    }

    return try {
      val message = MulticastMessage.builder()
        .addAllTokens(listOf(token))
        .setNotification(
          Notification.builder()
            .setTitle(payload.title)
            .setBody(payload.body)
            .build(),
        )
        .putData("destination", payload.destination.name)
        .putData("route", payload.route)
        .putData("proposalId", payload.proposalId)
        .putData("stagedChangesCount", payload.stagedChangesCount.toString())
        .putData("click_action", "FLUTTER_NOTIFICATION_CLICK")
        .build()

      val response = FirebaseMessaging.getInstance().sendEachForMulticast(message)
      println(
        "Successfully sent FCM notification to installation ${installation.id}: ${response.successCount} succeeded",
      )
      response.successCount > 0
    } catch (e: FirebaseMessagingException) {
      System.err.println("Failed to send FCM to installation ${installation.id} ($token): ${e.message}")
      false
    } catch (e: FirebaseException) {
      System.err.println("Failed to send FCM to installation ${installation.id} ($token): ${e.message}")
      false
    } catch (e: IllegalArgumentException) {
      System.err.println("Failed to send FCM to installation ${installation.id} ($token): ${e.message}")
      false
    } catch (e: IllegalStateException) {
      System.err.println("Failed to send FCM to installation ${installation.id} ($token): ${e.message}")
      false
    }
  }

  /**
   * Convenient helper to construct and dispatch a notification when a new proposal is staged.
   */
  public fun notifyNewProposal(
    proposalId: String,
    stagedChangesCount: Int,
    summaryText: String = "$stagedChangesCount status transition(s) staged from recent emails.",
  ): Int {
    val payload = TrackerNotificationPayload.newBuilder()
      .setDestination(TopLevelDestination.TOP_LEVEL_DESTINATION_EDITS)
      .setRoute("trackeredits")
      .setProposalId(proposalId)
      .setTitle("Review Staged Email Updates")
      .setBody(summaryText)
      .setStagedChangesCount(stagedChangesCount)
      .setDispatchedAt(
        com.google.protobuf.Timestamp.newBuilder()
          .setSeconds(Instant.now().epochSecond)
          .build(),
      )
      .build()

    return dispatch(payload)
  }
}
