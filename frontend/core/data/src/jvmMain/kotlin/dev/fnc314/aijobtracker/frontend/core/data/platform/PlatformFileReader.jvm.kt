package dev.fnc314.aijobtracker.frontend.core.data.platform

import java.io.File

/** Actual platform implementation of [PlatformFileReader] for JVM / Desktop. */
public actual object PlatformFileReader {
  @Suppress("SwallowedException", "TooGenericExceptionCaught")
  public actual fun readText(path: String): String? = try {
    val file = File(path)
    if (file.exists() && file.isFile) {
      file.readText(Charsets.UTF_8)
    } else {
      null
    }
  } catch (e: Exception) {
    null
  }

  /**
   * Reads a local file without decoding its contents.
   *
   * @param path Absolute or relative local filesystem path to the file.
   * @return The file contents as bytes, or `null` if reading failed.
   */
  @Suppress("SwallowedException", "TooGenericExceptionCaught")
  public actual fun readBytes(path: String): ByteArray? = try {
    val file = File(path)
    if (file.exists() && file.isFile) {
      file.readBytes()
    } else {
      null
    }
  } catch (e: Exception) {
    null
  }
}
