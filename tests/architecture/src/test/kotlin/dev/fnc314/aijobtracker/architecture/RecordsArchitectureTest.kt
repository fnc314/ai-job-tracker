package dev.fnc314.aijobtracker.architecture

import com.lemonappdev.konsist.api.verify.assertTrue
import dev.fnc314.aijobtracker.testing.common.BaseArchitectureTest
import kotlin.test.Test

/**
 * Architecture test suite for `records` subsystem (`records-proto` and `records-parser`).
 *
 * Enforces architectural boundaries, naming standards, zero Android framework dependency leakage,
 * and comprehensive KDoc documentation on every public declaration.
 */
public class RecordsArchitectureTest : BaseArchitectureTest() {

  /** Verifies that `records` contains no Android or AndroidX imports. */
  @Test
  public fun `no android imports exist within records project`() {
    recordsScope
      .files
      .assertTrue { file ->
        file.imports.none { it.name.startsWith("android.") || it.name.startsWith("androidx.") }
      }
  }

  /** Verifies that all production source files in `records` reside under `dev.fnc314.aijobtracker.records`. */
  @Test
  public fun `all records source files reside within dev fnc314 aijobtracker records package`() {
    recordsScope
      .files
      .filterNot {
        it.path.contains(
          "/test/",
        ) || it.path.contains("/jvmTest/") || it.path.contains("/build/") || it.path.contains("/bin/")
      }
      .assertTrue { file ->
        file.packagee?.name?.startsWith("dev.fnc314.aijobtracker.records") == true
      }
  }

  /** Verifies that all public functions in `records:parser` declare explicit return types. */
  @Test
  public fun `all public declarations in parser have explicit return types`() {
    recordsScope
      .functions()
      .filter { it.hasPublicModifier }
      .filter { it.containingFile.path.contains("/parser/") }
      .filterNot {
        it.containingFile.path.contains(
          "/test/",
        ) || it.containingFile.path.contains(
          "/jvmTest/",
        ) || it.containingFile.path.contains("/build/") || it.containingFile.path.contains("/bin/")
      }
      .assertTrue { it.hasReturnType() || it.hasBlockBody }
  }

  /** Verifies that `records` does not contain standalone `*ByString` lookup maps or `EnumMapping`. */
  @Test
  public fun `no standalone ByString enum lookup maps or EnumMapping monolith exist in records`() {
    recordsScope
      .properties()
      .assertTrue { prop -> !prop.name.endsWith("ByString") }

    recordsScope
      .objects()
      .assertTrue { obj -> obj.name != "EnumMapping" }
  }

  /** Verifies that all public production declarations in `records` have KDoc. */
  @Test
  public fun `all public declarations in records have KDoc`() {
    val decls = recordsScope.classes() +
      recordsScope.interfaces() +
      recordsScope.objects() +
      recordsScope.functions() +
      recordsScope.properties()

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
}
