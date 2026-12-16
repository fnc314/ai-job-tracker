package dev.fnc314.aijobtracker.backend

import com.google.cloud.firestore.FirestoreException
import com.google.firebase.FirebaseException
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respondText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.util.concurrent.ExecutionException
import kotlin.system.exitProcess

/**
 * Shared exception-handling utilities for Ktor route handlers and CLI entry points.
 *
 * Narrows exception handling to expected failure types while preserving coroutine cancellation
 * and eliminating duplicated catch blocks across endpoints.
 */
internal object BackendRouteErrors {
  /** Executes [block] for [call], mapping expected exceptions to JSON error responses with [status]. */
  internal suspend inline fun executeRoute(
    call: ApplicationCall,
    status: HttpStatusCode = HttpStatusCode.InternalServerError,
    crossinline onErrorPayload: (Throwable) -> String = ::defaultErrorJson,
    crossinline block: suspend () -> Unit,
  ) {
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: SerializationException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: IllegalArgumentException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: IllegalStateException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: FirestoreException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: FirebaseException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: ExecutionException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      respondError(call, status, onErrorPayload(e))
    } catch (e: IOException) {
      respondError(call, status, onErrorPayload(e))
    } catch (e: SecurityException) {
      respondError(call, status, onErrorPayload(e))
    }
  }

  /** Writes JSON [payload] to [call] with HTTP [status]. */
  internal suspend fun respondError(
    call: ApplicationCall,
    status: HttpStatusCode,
    payload: String,
  ) {
    call.respondText(payload, ContentType.Application.Json, status = status)
  }

  /** Serializes [error] into a standard `{"status":"ERROR","message":"..."}` JSON payload. */
  internal fun defaultErrorJson(error: Throwable): String {
    val escaped = escapeJson(error.message.orEmpty())
    return """{"status":"ERROR","message":"$escaped"}"""
  }

  /** Escapes backslashes, quotes, and newlines in [value] for safe embedding in a JSON string literal. */
  internal fun escapeJson(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")

  /** Runs CLI [block] for [operationName], reporting expected failures to stderr and exiting non-zero. */
  internal inline fun executeCli(operationName: String, block: () -> Any) {
    try {
      val result = block()
      println("$operationName complete: $result")
    } catch (e: IllegalArgumentException) {
      reportCliFailure(operationName, e)
    } catch (e: IllegalStateException) {
      reportCliFailure(operationName, e)
    } catch (e: FirestoreException) {
      reportCliFailure(operationName, e)
    } catch (e: FirebaseException) {
      reportCliFailure(operationName, e)
    } catch (e: ExecutionException) {
      reportCliFailure(operationName, e)
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      reportCliFailure(operationName, e)
    } catch (e: IOException) {
      reportCliFailure(operationName, e)
    } catch (e: SerializationException) {
      reportCliFailure(operationName, e)
    }
  }

  private fun reportCliFailure(operationName: String, error: Throwable) {
    System.err.println("Error during $operationName (${error::class.simpleName}): ${error.message}")
    exitProcess(1)
  }
}
