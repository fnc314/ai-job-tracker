package dev.fnc314.aijobtracker.frontend.core.data.platform

import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.stringWithContentsOfFile
import platform.posix.memcpy

/** Actual platform implementation of [PlatformFileReader] for iOS. */
public actual object PlatformFileReader {
  @OptIn(ExperimentalForeignApi::class)
  public actual fun readText(path: String): String? = try {
    NSString.stringWithContentsOfFile(
      path = path,
      encoding = NSUTF8StringEncoding,
      error = null,
    )
  } catch (e: Exception) {
    AppLogger.w("PlatformFileReader") { "Failed to read file at $path: ${e.message}" }
    null
  }

  /**
   * Reads a local file without decoding its contents.
   *
   * @param path Absolute or relative local filesystem path to the file.
   * @return The file contents as bytes, or `null` if reading failed.
   */
  @OptIn(ExperimentalForeignApi::class)
  public actual fun readBytes(path: String): ByteArray? = try {
    val data = NSData.dataWithContentsOfFile(path) ?: return null
    if (data.length == 0uL) {
      return ByteArray(0)
    }
    val source = data.bytes ?: return null
    ByteArray(data.length.toInt()).also { bytes ->
      bytes.usePinned { destination ->
        memcpy(destination.addressOf(0), source, data.length)
      }
    }
  } catch (e: Exception) {
    AppLogger.w("PlatformFileReader") { "Failed to read file at $path: ${e.message}" }
    null
  }
}
