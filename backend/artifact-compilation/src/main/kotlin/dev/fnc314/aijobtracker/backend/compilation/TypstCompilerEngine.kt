package dev.fnc314.aijobtracker.backend.compilation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Executes the system `typst` CLI in a sandboxed working directory to compile Typst markup into PDF.
 *
 * @property compilerExecutable Path or command name for the Typst executable (defaults to `typst`).
 * @property rootDir Optional Typst `--root` directory used to resolve `#import` template paths.
 * @property timeoutSeconds Maximum time in seconds to wait for compilation before aborting.
 */
public class TypstCompilerEngine(
  private val compilerExecutable: String = "typst",
  private val rootDir: File? = null,
  private val timeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS,
) : DocumentCompilerEngine {

  override fun invoke(sourceContent: String, targetFilename: String): Flow<CompilationResult> = flow {
    emit(compileInSandbox(sourceContent, targetFilename))
  }.flowOn(Dispatchers.IO)

  private fun compileInSandbox(sourceContent: String, targetFilename: String): CompilationResult {
    val tempDir = File.createTempFile("typst_build_", "").apply {
      delete()
      mkdirs()
    }

    return try {
      val typFile = File(tempDir, "document.typ")
      val pdfFile = File(tempDir, "document.pdf")
      typFile.writeText(sourceContent)

      val command = buildList {
        add(compilerExecutable)
        add("compile")
        val resolvedRoot = rootDir
        if (resolvedRoot != null && resolvedRoot.exists()) {
          add("--root")
          add(resolvedRoot.absolutePath)
        }
        add(typFile.absolutePath)
        add(pdfFile.absolutePath)
      }

      val process = ProcessBuilder(command)
        .directory(tempDir)
        .redirectErrorStream(true)
        .start()

      val completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
      val logOutput = process.inputStream.bufferedReader().use { it.readText() }

      if (!completed) {
        process.destroyForcibly()
        CompilationResult(
          success = false,
          artifactName = targetFilename,
          log = "Compilation timed out after $timeoutSeconds seconds.\n$logOutput",
        )
      } else {
        buildExitResult(pdfFile, targetFilename, process.exitValue(), logOutput)
      }
    } catch (e: IOException) {
      CompilationResult(
        success = false,
        artifactName = targetFilename,
        log = "Error launching $compilerExecutable: ${e.message}",
      )
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      CompilationResult(
        success = false,
        artifactName = targetFilename,
        log = "Compilation interrupted for $compilerExecutable: ${e.message}",
      )
    } finally {
      tempDir.deleteOnExit()
    }
  }

  private fun buildExitResult(
    pdfFile: File,
    targetFilename: String,
    exitCode: Int,
    logOutput: String,
  ): CompilationResult = if (exitCode == 0 && pdfFile.exists()) {
    CompilationResult(
      success = true,
      artifactName = targetFilename,
      artifactUrl = pdfFile.absolutePath,
      log = logOutput,
    )
  } else {
    CompilationResult(
      success = false,
      artifactName = targetFilename,
      log = "Compilation failed with exit code $exitCode.\n$logOutput",
    )
  }

  private companion object {
    private const val DEFAULT_TIMEOUT_SECONDS: Long = 30L
  }
}
