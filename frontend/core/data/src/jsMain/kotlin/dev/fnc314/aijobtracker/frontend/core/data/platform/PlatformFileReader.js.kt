package dev.fnc314.aijobtracker.frontend.core.data.platform

/**
 * Web platform cannot access local filesystem directly.
 * Always returns null.
 */
public actual object PlatformFileReader {
  public actual fun readText(path: String): String? = null

  /**
   * Returns null because browser code cannot access local files by path.
   *
   * @param path Absolute or relative local filesystem path to the file.
   * @return Always null on the web platform.
   */
  public actual fun readBytes(path: String): ByteArray? = null
}
