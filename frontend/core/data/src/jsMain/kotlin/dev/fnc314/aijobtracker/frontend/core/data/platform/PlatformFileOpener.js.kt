package dev.fnc314.aijobtracker.frontend.core.data.platform

import kotlinx.browser.window

/** Platform file opener that navigates the current browser tab to remote URLs. */
public actual class PlatformFileOpener public actual constructor() {
  /**
   * Navigates the current browser tab to a URL.
   *
   * @param url URL to open.
   * @return `Unit` after requesting navigation.
   */
  public actual fun openUrl(url: String) {
    window.location.assign(url)
  }

  /**
   * Logs a PDF opening request; callers are responsible for PDF rendering in the browser.
   *
   * @param url PDF URL.
   * @return `Unit` after logging the request.
   */
  public actual fun openPdf(url: String) {
    println("Opening PDF: $url")
  }

  /**
   * Logs a local file opening request; callers are responsible for browser file access.
   *
   * @param path Local file path.
   * @return `Unit` after logging the request.
   */
  public actual fun openFile(path: String) {
    println("Opening file: $path")
  }
}
