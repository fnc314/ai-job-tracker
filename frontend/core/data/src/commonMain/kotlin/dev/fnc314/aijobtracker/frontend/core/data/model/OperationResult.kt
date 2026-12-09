package dev.fnc314.aijobtracker.frontend.core.data.model

/**
 * Explicit outcome state for fallible data and domain operations.
 *
 * Callers pattern-match [Success] and [Failure] directly without relying on `try`/`catch`
 * for expected remote, validation, or persistence failures.
 *
 * @param T Payload type produced on success.
 */
public sealed interface OperationResult<out T> {

  /**
   * Operation succeeded and produced [value].
   *
   * @property value Resulting domain or data payload.
   */
  public data class Success<out T>(public val value: T) : OperationResult<T>

  /**
   * Operation failed with a descriptive [message] and optional underlying [cause].
   *
   * @property message Human-readable error explanation suitable for presentation or logging.
   * @property cause Optional originating [Throwable] for diagnostics.
   */
  public data class Failure(public val message: String, public val cause: Throwable? = null) :
    OperationResult<Nothing>
}
