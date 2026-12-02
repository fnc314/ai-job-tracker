package dev.fnc314.aijobtracker.backend.skills.runtime

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolErrorRecord
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * Exception indicating a deterministic HTTP 4xx client/validation error from `@backend` that must
 * not trigger local fallback even when running in [SkillExecutionMode.AUTO].
 *
 * @property statusCode HTTP client error status code (`400..499`).
 * @param message Diagnostic summary returned by `@backend`.
 */
public class SkillRemoteClientException(
  /** HTTP client error status code returned by `@backend`. */
  public val statusCode: Int,
  message: String,
) : RuntimeException(message)

/**
 * Exception indicating `@backend` could not be reached or failed with a transient 5xx/transport
 * error.
 *
 * @param message Diagnostic explanation.
 * @param cause Underlying transport failure when available.
 */
public class SkillRemoteTransportException(
  message: String,
  cause: Throwable? = null,
) : RuntimeException(message, cause)

/**
 * Reusable [CliktCommand] base class providing canonical `--format`, `--mode`, `--remote-url`,
 * `--api-key`, and `--pretty` options together with `[local, auto, remote]` routing.
 *
 * @param commandName CLI command name displayed in Clikt usage text.
 * @property skillId Optional typed [SkillId] attached to emitted error payloads.
 */
public abstract class SkillCommand(
  commandName: String,
  protected val skillId: SkillId? = null,
) : CliktCommand(name = commandName) {
  /**
   * Output format option (`json`, `table`, or `plain`).
   */
  protected val format: String by option(
    "--format",
    help = "Output format (json, table, plain)",
  ).default("json")

  /**
   * Execution mode option (`auto`, `local`, or `remote`).
   */
  protected val mode: String by option(
    "--mode",
    envvar = "SKILL_EXEC_MODE",
    help = "Execution mode (auto, local, remote)",
  ).default("auto")

  /**
   * Remote `@backend` base URL when offloading HTTP execution.
   */
  protected val remoteUrl: String? by option(
    "--remote-url",
    envvar = "JOB_TRACKER_BACKEND_URL",
    help = "Remote backend base URL",
  )

  /**
   * Optional API key sent as `X-Api-Key` when calling `@backend`.
   */
  protected val apiKey: String? by option(
    "--api-key",
    envvar = "JOB_TRACKER_API_KEY",
    help = "Backend API key",
  )

  /**
   * Pretty-print multi-line JSON output when enabled.
   */
  protected val pretty: Boolean by option(
    "--pretty",
    help = "Pretty-print JSON output",
  ).flag(default = false)

  /**
   * Resolves [format] to a typed [SkillOutputFormat].
   *
   * @return Parsed [SkillOutputFormat].
   */
  protected fun outputFormat(): SkillOutputFormat = SkillOutputFormat.fromArg(format)

  /**
   * Resolves [mode] to a typed [SkillExecutionMode].
   *
   * @return Parsed [SkillExecutionMode].
   */
  protected fun executionMode(): SkillExecutionMode = SkillExecutionMode.fromArg(mode)

  /**
   * Executes either [remoteCall] or [localCall] according to [executionMode] and [remoteUrl].
   *
   * - [SkillExecutionMode.LOCAL]: always executes [localCall].
   * - [SkillExecutionMode.REMOTE]: requires non-blank [remoteUrl] and fails fast on any error.
   * - [SkillExecutionMode.AUTO]: calls [remoteCall] when [remoteUrl] is configured, falling back to
   *   [localCall] on transport/5xx errors while rethrowing 4xx [SkillRemoteClientException]s.
   *
   * @param remoteCall Suspend lambda executing the request against `@backend`.
   * @param localCall Suspend lambda executing locally via deterministic Kotlin logic.
   * @return Result produced by the selected execution path.
   */
  protected fun <T> runWithMode(
    remoteCall: suspend (baseUrl: String, apiKey: String?) -> T,
    localCall: suspend () -> T,
  ): T =
    runBlocking {
      SkillModeRouter.dispatch(
        mode = executionMode(),
        remoteUrl = remoteUrl,
        apiKey = apiKey,
        remoteCall = remoteCall,
        localCall = localCall,
      )
    }

  /**
   * Writes a canonical [SkillToolErrorRecord] JSON payload to `stderr` and exits with code `1`.
   *
   * @param code Machine-readable error code string.
   * @param message Human-readable diagnostic summary.
   * @param retryable Whether retrying the operation may succeed.
   * @return Never returns normally; throws Clikt [ProgramResult] with status `1`.
   */
  protected fun emitErrorAndExit(
    code: String,
    message: String,
    retryable: Boolean = false,
  ): Nothing {
    val payload = SkillToolErrorRecord(
      error = message,
      code = code,
      skillId = skillId,
      retryable = retryable,
    )
    System.err.println(SkillOutputRenderer.renderError(payload, pretty = pretty))
    throw ProgramResult(statusCode = 1)
  }
}

/**
 * Pure dispatcher encapsulating `[local, auto, remote]` execution routing.
 */
public object SkillModeRouter {
  /**
   * Routes a skill invocation across [SkillExecutionMode.LOCAL], [SkillExecutionMode.AUTO], and
   * [SkillExecutionMode.REMOTE].
   *
   * @param mode Selected [SkillExecutionMode].
   * @param remoteUrl Configured `@backend` base URL, or null/blank when offline.
   * @param apiKey Optional `X-Api-Key` token.
   * @param remoteCall Suspend handler targeting `@backend`.
   * @param localCall Suspend handler executing locally.
   * @return Result from remote or local execution.
   */
  public suspend fun <T> dispatch(
    mode: SkillExecutionMode,
    remoteUrl: String?,
    apiKey: String?,
    remoteCall: suspend (baseUrl: String, apiKey: String?) -> T,
    localCall: suspend () -> T,
  ): T {
    val trimmedUrl = remoteUrl?.trim().orEmpty()
    return when (mode) {
      SkillExecutionMode.LOCAL -> localCall()
      SkillExecutionMode.REMOTE -> invokeRemoteRequired(trimmedUrl, apiKey, remoteCall)
      SkillExecutionMode.AUTO -> invokeAutoWithFallback(trimmedUrl, apiKey, remoteCall, localCall)
    }
  }

  private suspend fun <T> invokeRemoteRequired(
    trimmedUrl: String,
    apiKey: String?,
    remoteCall: suspend (baseUrl: String, apiKey: String?) -> T,
  ): T {
    if (trimmedUrl.isEmpty()) {
      throw SkillRemoteTransportException(
        "Execution mode 'remote' requires --remote-url or JOB_TRACKER_BACKEND_URL.",
      )
    }
    return remoteCall(trimmedUrl.trimEnd('/'), apiKey)
  }

  private suspend fun <T> invokeAutoWithFallback(
    trimmedUrl: String,
    apiKey: String?,
    remoteCall: suspend (baseUrl: String, apiKey: String?) -> T,
    localCall: suspend () -> T,
  ): T {
    if (trimmedUrl.isEmpty()) {
      return localCall()
    }
    return try {
      remoteCall(trimmedUrl.trimEnd('/'), apiKey)
    } catch (expected: SkillRemoteTransportException) {
      expected.message
      localCall()
    } catch (expected: HttpRequestTimeoutException) {
      expected.message
      localCall()
    } catch (expected: IOException) {
      expected.message
      localCall()
    }
  }
}
