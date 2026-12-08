package dev.fnc314.aijobtracker.frontend.core.data.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/** Platform file opener that launches remote URLs through the iOS application handler. */
public actual class PlatformFileOpener public actual constructor() {
  /**
   * Opens a URL through the iOS application handler when the string is a valid URL.
   *
   * @param url URL to open.
   * @return `Unit` after dispatching the URL or ignoring it when invalid.
   */
  public actual fun openUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(
      nsUrl,
      options = emptyMap<Any?, Any?>(),
      completionHandler = null,
    )
  }

  /**
   * Logs a PDF opening request; PDF handling is currently delegated to callers on iOS.
   *
   * @param url PDF URL.
   * @return `Unit` after logging the request.
   */
  public actual fun openPdf(url: String) {
    println("Opening PDF: $url")
  }

  /**
   * Logs a local file opening request; local file handling is currently delegated to callers on iOS.
   *
   * @param path Local file path.
   * @return `Unit` after logging the request.
   */
  public actual fun openFile(path: String) {
    println("Opening file: $path")
  }
}
