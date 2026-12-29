package dev.fnc314.aijobtracker.frontend.core.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Controller wrapping the Navigation 3 user-owned [NavBackStack].
 *
 * Provides operations to push, pop, and reset navigation states.
 *
 * @property backStack Active snapshot-state back stack of [PlatformNavKey] entries.
 */
public class Navigator(public val backStack: NavBackStack<PlatformNavKey>) {
  /**
   * Navigates to [key] according to [behavior].
   *
   * @param key Target navigation key.
   * @param behavior Back-stack insertion strategy ([NavBackStackBehavior.ADD] or
   *   [NavBackStackBehavior.DEDUPLICATE]).
   */
  public fun navigate(key: JobApplicationsTrackerNavKey, behavior: NavBackStackBehavior = NavBackStackBehavior.ADD) {
    when (behavior) {
      NavBackStackBehavior.ADD -> {
        backStack.add(key)
      }

      NavBackStackBehavior.DEDUPLICATE -> {
        val existingIndex = backStack.indexOfLast { it == key }
        if (existingIndex >= 0) {
          while (backStack.size > existingIndex + 1) {
            backStack.removeLastOrNull()
          }
        } else {
          backStack.add(key)
        }
      }
    }
  }

  /** Pops the top entry from the back stack if more than one entry exists. */
  public fun popBackStack(): Boolean {
    if (backStack.size > 1) {
      backStack.removeLastOrNull()
      return true
    }
    return false
  }

  /** Pops all entries except the root entry. */
  public fun popToRoot() {
    if (backStack.size > 1) {
      val root = backStack.first()
      backStack.clear()
      backStack.add(root)
    }
  }

  /** Replaces the entire back stack with a new root key. */
  public fun switchRoot(key: JobApplicationsTrackerNavKey) {
    backStack.clear()
    backStack.add(key)
  }
}
