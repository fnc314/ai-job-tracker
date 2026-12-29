package dev.fnc314.aijobtracker.frontend.core.navigation

import kotlinx.serialization.Serializable

/**
 * Strategy controlling how top-level destinations are added to the navigation back stack.
 */
@Serializable
public enum class NavBackStackBehavior {
  /** Always pushes a new entry onto the top of the back stack. */
  ADD,

  /** Pops back to the existing instance on the back stack if present, otherwise pushes. */
  DEDUPLICATE,
}
