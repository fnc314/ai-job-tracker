package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import kotlinx.browser.document

/**
 * Web WasmJS implementation of [AppIconSwitcher] updating the browser tab SVG favicon.
 */
public actual object AppIconSwitcher {
  private fun iconHref(variant: AppIconVariant): String = when (variant) {
    AppIconVariant.ORIGINAL -> "icons/original.svg"
    AppIconVariant.RED_ON_BLACK -> "icons/red_on_black.svg"
    AppIconVariant.INVERTED_ORIGINAL -> "icons/inverted_original.svg"
    AppIconVariant.INVERTED_RED -> "icons/inverted_red.svg"
    AppIconVariant.PRIDE_RAINBOW_FIELD -> "icons/pride_rainbow_field.svg"
    AppIconVariant.PRIDE_RAINBOW_LETTERS -> "icons/pride_rainbow_letters.svg"
    AppIconVariant.MONOTONE_TINTABLE -> "icons/monotone_tintable.svg"
  }

  /**
   * Updates `<link rel="icon">` in `document.head` to the SVG for [variant].
   *
   * @param variant The selected [AppIconVariant] to activate.
   */
  public actual fun applyIcon(variant: AppIconVariant) {
    document.querySelector("link[rel='icon']")?.setAttribute("href", iconHref(variant))
  }
}
