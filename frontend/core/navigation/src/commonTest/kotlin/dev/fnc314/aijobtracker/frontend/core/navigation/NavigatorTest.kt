package dev.fnc314.aijobtracker.frontend.core.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals

@Serializable
private data object RouteA : JobApplicationsTrackerNavKey {
  override val titleRes get() = error("unused")
}

@Serializable
private data object RouteB : JobApplicationsTrackerNavKey {
  override val titleRes get() = error("unused")
}

@Serializable
private data object RouteC : JobApplicationsTrackerNavKey {
  override val titleRes get() = error("unused")
}

@Serializable
private data object RouteD : JobApplicationsTrackerNavKey {
  override val titleRes get() = error("unused")
}

@Serializable
private data class DetailRoute(val id: String) : JobApplicationsTrackerNavKey {
  override val titleRes get() = error("unused")
}

class NavigatorTest {
  @Test
  fun navigateWithAddAlwaysPushesDuplicates() {
    val backStack = NavBackStack<NavKey>(RouteA)
    val navigator = Navigator(backStack)

    navigator.navigate(RouteD, NavBackStackBehavior.ADD)
    navigator.navigate(RouteC, NavBackStackBehavior.ADD)
    navigator.navigate(RouteD, NavBackStackBehavior.ADD)
    navigator.navigate(RouteC, NavBackStackBehavior.ADD)

    assertEquals(listOf<NavKey>(RouteA, RouteD, RouteC, RouteD, RouteC), backStack.toList())
  }

  @Test
  fun navigateWithDeduplicateRestoresPreviousInstance() {
    val backStack = NavBackStack<NavKey>(RouteA)
    val navigator = Navigator(backStack)

    navigator.navigate(RouteD, NavBackStackBehavior.DEDUPLICATE)
    navigator.navigate(RouteC, NavBackStackBehavior.DEDUPLICATE)
    navigator.navigate(RouteD, NavBackStackBehavior.DEDUPLICATE)

    assertEquals(listOf<NavKey>(RouteA, RouteD), backStack.toList())
  }

  @Test
  fun navigateWithDeduplicatePopsNestedDetailsAboveExistingTopLevel() {
    val backStack = NavBackStack<NavKey>(RouteA)
    val navigator = Navigator(backStack)

    navigator.navigate(RouteB, NavBackStackBehavior.DEDUPLICATE)
    navigator.navigate(DetailRoute("1"))
    navigator.navigate(RouteC, NavBackStackBehavior.DEDUPLICATE)
    navigator.navigate(RouteB, NavBackStackBehavior.DEDUPLICATE)

    assertEquals(listOf<NavKey>(RouteA, RouteB), backStack.toList())
  }
}
