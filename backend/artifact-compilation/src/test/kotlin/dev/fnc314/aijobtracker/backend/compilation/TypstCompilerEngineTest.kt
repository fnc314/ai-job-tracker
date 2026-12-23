package dev.fnc314.aijobtracker.backend.compilation

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests for [TypstCompilerEngine] and [DocumentCompilerService].
 */
internal class TypstCompilerEngineTest {

  @Test
  fun missingExecutableReturnsFailureResult() = runBlocking {
    val engine = TypstCompilerEngine(compilerExecutable = "nonexistent-typst-binary-xyz")
    val service = DocumentCompilerService(engine)

    val result = service.compileTypst("= Hello Typst", "test_resume.pdf").first()

    assertFalse(result.success)
    assertEquals("test_resume.pdf", result.artifactName)
    assertTrue(result.log.contains("Error launching"))
  }

  @Test
  fun customEngineIsInvokedByService() = runBlocking {
    val stubEngine = DocumentCompilerEngine { source, filename ->
      kotlinx.coroutines.flow.flowOf(
        CompilationResult(
          success = source.contains("#resume"),
          artifactName = filename,
          artifactUrl = "/tmp/$filename",
          log = "ok",
        ),
      )
    }
    val service = DocumentCompilerService(stubEngine)

    val result = service.compileTypst("#resume()", "main_acme.pdf").first()

    assertTrue(result.success)
    assertEquals("main_acme.pdf", result.artifactName)
    assertEquals("/tmp/main_acme.pdf", result.artifactUrl)
  }
}
