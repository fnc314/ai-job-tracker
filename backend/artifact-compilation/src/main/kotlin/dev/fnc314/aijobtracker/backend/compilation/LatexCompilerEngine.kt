package dev.fnc314.aijobtracker.backend.compilation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Executes system `pdflatex` or `xelatex` commands in a sandboxed working directory.
 */
public class LatexCompilerEngine(
    private val compilerExecutable: String = "pdflatex",
    private val timeoutSeconds: Long = 30
) : DocumentCompilerEngine {

    override fun invoke(
        sourceContent: String,
        targetFilename: String
    ): Flow<CompilationResult> = flow {
        emit(compileInSandbox(sourceContent, targetFilename))
    }.flowOn(Dispatchers.IO)

    private fun compileInSandbox(
        sourceContent: String,
        targetFilename: String
    ): CompilationResult {
        val tempDir = File.createTempFile("latex_build_", "").apply {
            delete()
            mkdirs()
        }

        return try {
            val texFile = File(tempDir, "document.tex")
            texFile.writeText(sourceContent)

            val process = ProcessBuilder(
                compilerExecutable,
                "-interaction=nonstopmode",
                "-halt-on-error",
                texFile.name
            )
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
                    log = "Compilation timed out after $timeoutSeconds seconds.\n$logOutput"
                )
            } else {
                buildExitResult(tempDir, targetFilename, process.exitValue(), logOutput)
            }
        } catch (e: IOException) {
            CompilationResult(
                success = false,
                artifactName = targetFilename,
                log = "Error launching $compilerExecutable: ${e.message}"
            )
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            CompilationResult(
                success = false,
                artifactName = targetFilename,
                log = "Compilation interrupted for $compilerExecutable: ${e.message}"
            )
        } finally {
            // Keep cleanup safe
            tempDir.deleteOnExit()
        }
    }

    private fun buildExitResult(
        tempDir: File,
        targetFilename: String,
        exitCode: Int,
        logOutput: String
    ): CompilationResult {
        val pdfFile = File(tempDir, "document.pdf")
        return if (exitCode == 0 && pdfFile.exists()) {
            CompilationResult(
                success = true,
                artifactName = targetFilename,
                artifactUrl = pdfFile.absolutePath,
                log = logOutput
            )
        } else {
            CompilationResult(
                success = false,
                artifactName = targetFilename,
                log = "Compilation failed with exit code $exitCode.\n$logOutput"
            )
        }
    }
}
