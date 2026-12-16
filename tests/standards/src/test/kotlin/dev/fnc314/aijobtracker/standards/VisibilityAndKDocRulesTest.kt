package dev.fnc314.aijobtracker.standards

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoInterfaceDeclaration
import com.lemonappdev.konsist.api.provider.KoContainingDeclarationProvider
import com.lemonappdev.konsist.api.provider.KoKDocProvider
import com.lemonappdev.konsist.api.provider.modifier.KoActualModifierProvider
import com.lemonappdev.konsist.api.provider.modifier.KoOverrideModifierProvider
import com.lemonappdev.konsist.api.provider.modifier.KoVisibilityModifierProvider
import com.lemonappdev.konsist.api.verify.assertTrue
import dev.fnc314.aijobtracker.testing.common.BaseArchitectureTest
import kotlin.test.Test

/**
 * Repository-wide architectural tests enforcing explicit visibility modifiers (aligning with `explicitApi`)
 * and mandatory KDoc documentation for every declaration more visible than `private`, including `tests/` itself.
 */
public class VisibilityAndKDocRulesTest : BaseArchitectureTest() {

  /** Verifies all non-private declarations in `records` have KDoc. */
  @Test
  public fun `all declarations more visible than private in records have KDoc`() {
    recordsScope.assertNonPrivateDeclarationsHaveKDoc()
  }

  /** Verifies all non-private declarations in `backend` have KDoc. */
  @Test
  public fun `all declarations more visible than private in backend have KDoc`() {
    backendScope.assertNonPrivateDeclarationsHaveKDoc()
  }

  /** Verifies all non-private declarations in `gradle/tools` have KDoc. */
  @Test
  public fun `all declarations more visible than private in gradle tools have KDoc`() {
    gradleToolsScope.assertNonPrivateDeclarationsHaveKDoc()
  }

  /** Verifies all non-private declarations in `frontend` have KDoc. */
  @Test
  public fun `all declarations more visible than private in frontend have KDoc`() {
    frontendScope.assertNonPrivateDeclarationsHaveKDoc()
  }

  /** Verifies all non-private declarations in `internal` have KDoc. */
  @Test
  public fun `all declarations more visible than private in internal have KDoc`() {
    internalScope.assertNonPrivateDeclarationsHaveKDoc()
  }

  /** Verifies all non-private declarations in `tests` itself have KDoc. */
  @Test
  public fun `all declarations more visible than private in tests have KDoc`() {
    testsScope.assertNonPrivateDeclarationsHaveKDoc(excludeTestDirectories = false)
  }

  /** Verifies all production declarations in `records` declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in records have explicit visibility modifiers`() {
    recordsScope.assertExplicitVisibilityModifiers()
  }

  /** Verifies all production declarations in `backend` declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in backend have explicit visibility modifiers`() {
    backendScope.assertExplicitVisibilityModifiers()
  }

  /** Verifies all production declarations in `gradle/tools` declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in gradle tools have explicit visibility modifiers`() {
    gradleToolsScope.assertExplicitVisibilityModifiers()
  }

  /** Verifies all production declarations in `frontend` declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in frontend have explicit visibility modifiers`() {
    frontendScope.assertExplicitVisibilityModifiers()
  }

  /** Verifies all production declarations in `internal` declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in internal have explicit visibility modifiers`() {
    internalScope.assertExplicitVisibilityModifiers()
  }

  /** Verifies all declarations in `tests` itself declare explicit visibility modifiers. */
  @Test
  public fun `all declarations in tests have explicit visibility modifiers`() {
    testsScope.assertExplicitVisibilityModifiers(excludeTestDirectories = false)
  }

  private fun KoScope.assertNonPrivateDeclarationsHaveKDoc(excludeTestDirectories: Boolean = true) {
    val decls =
      (classes() + interfaces() + objects() + functions() + properties())
        .filterNot { isExcludedPath(it.containingFile.path, excludeTestDirectories) }
        .filter { it.isMoreVisibleThanPrivate() }
        .filterNot { (it as? KoActualModifierProvider)?.hasActualModifier == true }
        .filterNot { (it as? KoOverrideModifierProvider)?.hasOverrideModifier == true }

    decls.assertTrue { it.hasKDoc }
  }

  private fun KoScope.assertExplicitVisibilityModifiers(excludeTestDirectories: Boolean = true) {
    val decls =
      (classes() + interfaces() + objects() + functions() + properties())
        .filterNot { isExcludedPath(it.containingFile.path, excludeTestDirectories) }

    decls.assertTrue {
      it.hasPublicModifier ||
        it.hasInternalModifier ||
        it.hasPrivateModifier ||
        it.hasProtectedModifier ||
        (it as? KoOverrideModifierProvider)?.hasOverrideModifier == true ||
        (it as? KoContainingDeclarationProvider)?.containingDeclaration is KoInterfaceDeclaration
    }
  }

  private fun isExcludedPath(path: String, excludeTestDirectories: Boolean): Boolean {
    if (path.contains("/build/") || path.contains("/bin/")) {
      return true
    }
    if (!excludeTestDirectories) {
      return false
    }
    return path.contains("/test/") ||
      path.contains("/jvmTest/") ||
      path.contains("/androidTest/") ||
      path.contains("/commonTest/") ||
      path.contains("/jsTest/") ||
      path.contains("/wasmJsTest/") ||
      path.contains("/iosTest/")
  }

  private fun KoVisibilityModifierProvider.isMoreVisibleThanPrivate(): Boolean {
    if (hasPrivateModifier) {
      return false
    }
    return hasPublicModifier ||
      hasInternalModifier ||
      hasProtectedModifier ||
      (this as? KoContainingDeclarationProvider)?.containingDeclaration is KoInterfaceDeclaration
  }
}
