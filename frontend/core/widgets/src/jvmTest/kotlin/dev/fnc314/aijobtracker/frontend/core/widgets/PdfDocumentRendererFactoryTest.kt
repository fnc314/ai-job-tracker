package dev.fnc314.aijobtracker.frontend.core.widgets

import kotlin.test.Test
import kotlin.test.assertNull

/** Tests safe handling of PDF renderer initialization across platform implementations. */
class PdfDocumentRendererFactoryTest {

  /** Verifies malformed document data is rejected without escaping the safe factory. */
  @Test
  fun `given malformed bytes when creating renderer then returns null`() {
    assertNull(createPdfDocumentRendererOrNull("not a PDF".encodeToByteArray()))
  }
}
