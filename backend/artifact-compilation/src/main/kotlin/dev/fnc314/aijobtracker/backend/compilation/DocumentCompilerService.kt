package dev.fnc314.aijobtracker.backend.compilation

import kotlinx.coroutines.flow.Flow

/**
 * Service orchestrating document compilation and PDF artifact generation via Typst.
 *
 * @param compilerEngine Optional [DocumentCompilerEngine] override (defaults to [TypstCompilerEngine]).
 */
public class DocumentCompilerService(private val compilerEngine: DocumentCompilerEngine? = null) {
  /**
   * Compiles Typst source text into a PDF artifact.
   *
   * @param typstSource Raw Typst markup string.
   * @param outputFileName Target artifact name (e.g. `main_resume.pdf`).
   * @return Flow containing the [CompilationResult].
   */
  public fun compileTypst(typstSource: String, outputFileName: String): Flow<CompilationResult> {
    val engine = compilerEngine ?: TypstCompilerEngine()
    return engine(typstSource, outputFileName)
  }
}
