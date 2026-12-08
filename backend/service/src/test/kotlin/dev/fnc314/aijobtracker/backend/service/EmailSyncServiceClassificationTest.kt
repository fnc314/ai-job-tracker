package dev.fnc314.aijobtracker.backend.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmailSyncServiceClassificationTest {
  @Test
  fun `classifyInterviewStatus distinguishes confirmation from request`() {
    assertEquals(
      "INTERVIEW_CONFIRMATION",
      EmailSyncService.classifyInterviewStatus("your interview is confirmed for tomorrow"),
    )
    assertEquals(
      "INTERVIEW_CONFIRMATION",
      EmailSyncService.classifyInterviewStatus("calendar invite: phone screen"),
    )
    assertEquals(
      "INTERVIEW_REQUEST",
      EmailSyncService.classifyInterviewStatus("we would like to schedule an interview"),
    )
  }

  @Test
  fun `isNoiseEmail ignores emails with job signals`() {
    assertFalse(
      EmailSyncService.isNoiseEmail(
        subject = "Application received",
        sender = "no-reply@greenhouse.io",
        snippet = "Thank you for your application",
        combinedLower = "application received no-reply@greenhouse.io thank you for your application",
      ),
    )
    assertTrue(
      EmailSyncService.isNoiseEmail(
        subject = "Weekly digest",
        sender = "newsletter@example.com",
        snippet = "Unsubscribe from this newsletter",
        combinedLower = "weekly digest newsletter@example.com unsubscribe from this newsletter",
      ),
    )
  }
}
