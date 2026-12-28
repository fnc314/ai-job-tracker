package dev.fnc314.aijobtracker.architecture

import com.lemonappdev.konsist.api.verify.assertTrue
import dev.fnc314.aijobtracker.testing.common.BaseArchitectureTest
import kotlin.test.Test

/**
 * Architecture test suite enforcing package and directory alignment.
 *
 * Checks that all packages start with the canonical root and match physical filesystem directory paths.
 */
public class PackageAndDirectoryArchitectureTest : BaseArchitectureTest() {

  /** Verifies `gradle/tools` packages start with the canonical `dev.fnc314.aijobtracker` root. */
  @Test
  public fun `gradle tools packages start with dev fnc314 aijobtracker`() {
    gradleToolsScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue {
        it.packagee?.name?.startsWith("dev.fnc314.aijobtracker") == true
      }
  }

  /** Verifies `gradle/tools` file directories match their declared Kotlin package names. */
  @Test
  public fun `gradle tools directory paths match package declarations`() {
    gradleToolsScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue { file ->
        val pkg = file.packagee?.name ?: return@assertTrue false
        val expectedSubpath = pkg.replace('.', '/')
        file.path.replace('\\', '/').substringBeforeLast('/').endsWith(expectedSubpath)
      }
  }

  /** Verifies `records` packages start with the canonical `dev.fnc314.aijobtracker` root. */
  @Test
  public fun `records parser packages start with dev fnc314 aijobtracker`() {
    recordsScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue {
        it.packagee?.name?.startsWith("dev.fnc314.aijobtracker") == true
      }
  }

  /** Verifies `records` file directories match their declared Kotlin package names. */
  @Test
  public fun `records parser directory paths match package declarations`() {
    recordsScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue { file ->
        val pkg = file.packagee?.name ?: return@assertTrue false
        val expectedSubpath = pkg.replace('.', '/')
        file.path.replace('\\', '/').substringBeforeLast('/').endsWith(expectedSubpath)
      }
  }

  /** Verifies `backend` packages start with `dev.fnc314.aijobtracker.backend`. */
  @Test
  public fun `backend packages start with dev fnc314 aijobtracker`() {
    backendScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue {
        it.packagee?.name?.startsWith("dev.fnc314.aijobtracker.backend") == true
      }
  }

  /** Verifies `backend` file directories match their declared Kotlin package names. */
  @Test
  public fun `backend directory paths match package declarations`() {
    backendScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue { file ->
        val pkg = file.packagee?.name ?: return@assertTrue false
        val expectedSubpath = pkg.replace('.', '/')
        file.path.replace('\\', '/').substringBeforeLast('/').endsWith(expectedSubpath)
      }
  }

  /** Verifies `frontend` packages start with `dev.fnc314.aijobtracker.frontend`. */
  @Test
  public fun `frontend packages start with dev fnc314 aijobtracker`() {
    frontendScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue { file ->
        val pkg = file.packagee?.name ?: return@assertTrue false
        pkg.startsWith("dev.fnc314.aijobtracker.frontend") ||
          (file.path.contains("/frontend/apps/internal/") && pkg.startsWith("dev.fnc314.aijobtracker.internal"))
      }
  }

  /** Verifies `frontend` file directories match their declared Kotlin package names. */
  @Test
  public fun `frontend directory paths match package declarations`() {
    frontendScope
      .files
      .filterNot { it.path.contains("/build/") || it.path.contains("/bin/") }
      .assertTrue { file ->
        val pkg = file.packagee?.name ?: return@assertTrue false
        val expectedSubpath = pkg.replace('.', '/')
        file.path.replace('\\', '/').substringBeforeLast('/').endsWith(expectedSubpath)
      }
  }
}
