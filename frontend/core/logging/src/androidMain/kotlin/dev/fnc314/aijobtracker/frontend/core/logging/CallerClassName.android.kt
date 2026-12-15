package dev.fnc314.aijobtracker.frontend.core.logging

private const val CALLER_STACK_DEPTH = 3

/**
 * Extracts the simple class name of the caller from the stack trace (Android).
 */
internal actual fun getCallerClassName(): String {
  // Stack trace: [0] = getStackTrace, [1] = callerClassName, [2] = defaultTag, [3] = caller
  val stackTrace = Throwable("Caller lookup").stackTrace
  val element = stackTrace.getOrNull(CALLER_STACK_DEPTH)
  if (element != null) {
    val className = element.className
    return className.substringAfterLast('.')
  }
  return "AppLogger"
}
