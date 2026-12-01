package dev.fnc314.aijobtracker.records.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubmissionImmutabilityTest {
  @Test
  fun `isSubmissionLocked locks SUBMITTED and post-submission states only`() {
    assertFalse(StatusNormalizer.isSubmissionLocked(null))
    assertFalse(StatusNormalizer.isSubmissionLocked(""))
    assertFalse(StatusNormalizer.isSubmissionLocked("RANKED"))
    assertFalse(StatusNormalizer.isSubmissionLocked("DRAFTING"))
    assertFalse(StatusNormalizer.isSubmissionLocked("DRAFTED"))
    assertFalse(StatusNormalizer.isSubmissionLocked("PULLED"))

    assertTrue(StatusNormalizer.isSubmissionLocked("SUBMITTED"))
    assertTrue(StatusNormalizer.isSubmissionLocked("applied"))
    assertTrue(StatusNormalizer.isSubmissionLocked("RECRUITER_SCREENED"))
    assertTrue(StatusNormalizer.isSubmissionLocked("INTERVIEWING"))
    assertTrue(StatusNormalizer.isSubmissionLocked("OFFER"))
    assertTrue(StatusNormalizer.isSubmissionLocked("HIRED"))
    assertTrue(StatusNormalizer.isSubmissionLocked("REJECTED"))
    assertTrue(StatusNormalizer.isSubmissionLocked("NO_RESPONSE"))
    assertTrue(StatusNormalizer.isSubmissionLocked("OFFER_DECLINED"))
    assertTrue(StatusNormalizer.isSubmissionLocked("APPLICATION_WITHDRAWN"))
  }

  @Test
  fun `canTransitionStatus blocks regression from submitted state to pre-submission`() {
    assertTrue(StatusNormalizer.canTransitionStatus("DRAFTING", "DRAFTED"))
    assertTrue(StatusNormalizer.canTransitionStatus("DRAFTED", "SUBMITTED"))
    assertTrue(StatusNormalizer.canTransitionStatus("SUBMITTED", "INTERVIEWING"))
    assertTrue(StatusNormalizer.canTransitionStatus("INTERVIEWING", "REJECTED"))

    assertFalse(StatusNormalizer.canTransitionStatus("SUBMITTED", "DRAFTED"))
    assertFalse(StatusNormalizer.canTransitionStatus("SUBMITTED", "DRAFTING"))
    assertFalse(StatusNormalizer.canTransitionStatus("SUBMITTED", "RANKED"))
    assertFalse(StatusNormalizer.canTransitionStatus("INTERVIEWING", "DRAFTED"))
    assertFalse(StatusNormalizer.canTransitionStatus("HIRED", "DRAFTING"))
  }

  @Test
  fun `isSubmissionFrozenKind distinguishes HR-visible submission artifacts from private outcome`() {
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("CV"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("artifact:cv"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("COVER_LETTER"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("artifact:cover-letter"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("APPLICATION_ANSWERS"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("artifact:application-answers"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("POSTING"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("artifact:posting"))
    assertTrue(ArtifactUtils.isSubmissionFrozenKind("artifact:job-description"))

    assertFalse(ArtifactUtils.isSubmissionFrozenKind("OUTCOME"))
    assertFalse(ArtifactUtils.isSubmissionFrozenKind("artifact:outcome"))
    assertFalse(ArtifactUtils.isSubmissionFrozenKind("ASSESSMENT"))
    assertFalse(ArtifactUtils.isSubmissionFrozenKind("artifact:other"))
    assertFalse(ArtifactUtils.isSubmissionFrozenKind(null))
  }

  @Test
  fun `inferArtifactKind classifies application_answers and standard files`() {
    assertEquals("artifact:cv", ArtifactUtils.inferArtifactKind("cv_oloid.pdf"))
    assertEquals("artifact:cv", ArtifactUtils.inferArtifactKind("main_oloid_android_architect.tex"))
    assertEquals("artifact:cover-letter", ArtifactUtils.inferArtifactKind("cover_oloid.pdf"))
    assertEquals("artifact:application-answers", ArtifactUtils.inferArtifactKind("application_answers.md"))
    assertEquals("artifact:application-answers", ArtifactUtils.inferArtifactKind("application-answers.md"))
    assertEquals("artifact:application-answers", ArtifactUtils.inferArtifactKind("application_questions.md"))
    assertEquals("artifact:posting", ArtifactUtils.inferArtifactKind("job_posting.md"))
    assertEquals("artifact:outcome", ArtifactUtils.inferArtifactKind("outcome.md"))
    assertEquals("artifact:other", ArtifactUtils.inferArtifactKind("notes.txt"))
  }
}
