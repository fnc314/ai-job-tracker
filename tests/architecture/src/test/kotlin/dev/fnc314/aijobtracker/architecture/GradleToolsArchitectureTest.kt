package dev.fnc314.aijobtracker.architecture

import com.lemonappdev.konsist.api.verify.assertTrue
import dev.fnc314.aijobtracker.testing.common.BaseArchitectureTest
import kotlin.test.Test

/**
 * Architecture test suite for `gradle/tools` project plugins.
 *
 * Enforces conventions and comprehensive KDoc documentation on every public declaration.
 */
public class GradleToolsArchitectureTest : BaseArchitectureTest() {

  /** Verifies that all public production declarations in `gradle/tools` have KDoc. */
  @Test
  public fun `all public declarations in gradle tools have KDoc`() {
    val decls = gradleToolsScope.classes() +
      gradleToolsScope.interfaces() +
      gradleToolsScope.objects() +
      gradleToolsScope.functions() +
      gradleToolsScope.properties()

    decls
      .filter { it.hasPublicModifier }
      .filterNot {
        it.containingFile.path.contains("/test/") ||
          it.containingFile.path.contains("/jvmTest/") ||
          it.containingFile.path.contains("/build/") ||
          it.containingFile.path.contains("/bin/")
      }
      .assertTrue { it.hasKDoc }
  }

  /** Verifies that all public production functions in `gradle/tools` declare explicit return types. */
  @Test
  public fun `all public functions in gradle tools have explicit return types`() {
    gradleToolsScope
      .functions()
      .filter { it.hasPublicModifier }
      .filterNot {
        it.containingFile.path.contains("/test/") ||
          it.containingFile.path.contains("/jvmTest/") ||
          it.containingFile.path.contains("/build/") ||
          it.containingFile.path.contains("/bin/")
      }
      .assertTrue { it.hasReturnType() }
  }
}
