package dev.fnc314.aijobtracker.architecture

import com.lemonappdev.konsist.api.provider.modifier.KoActualModifierProvider
import com.lemonappdev.konsist.api.provider.modifier.KoOverrideModifierProvider
import com.lemonappdev.konsist.api.verify.assertTrue
import dev.fnc314.aijobtracker.testing.common.BaseArchitectureTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue as kotlinAssertTrue

/**
 * Global architecture test suite for `frontend` multiplatform workspace.
 *
 * Verifies critical structural invariants defined in `frontend/AGENTS.md`:
 * 1. Zero rogue `Color()` calls outside of `Color.kt`.
 * 2. Option A UI Decoupling: UI feature modules depend on `core.widgets` and never import `core.designsystem` directly.
 * 3. All ViewModel declarations adhere to naming conventions.
 * 4. All public declarations contain comprehensive KDoc documentation.
 */
public class FrontendArchitectureTest : BaseArchitectureTest() {

  /** Verifies that `Color(...)` literals are never constructed outside `core/design-system`. */
  @Test
  public fun `no files outside of core design system call Color constructor`() {
    frontendScope
      .files
      .filterNot { it.path.contains("/core/design-system/") || it.path.contains("/build/") }
      .assertTrue { file ->
        !file.text.contains(Regex("""\bColor\(0x[0-9a-fA-F]+|\bColor\([0-9]+"""))
      }
  }

  /** Verifies that all `ViewModel` subclasses live in a `.ui` package and end with `ViewModel`. */
  @Test
  public fun `view models reside in ui package and end with ViewModel suffix`() {
    frontendScope
      .classes()
      .filter { it.hasParentWithName("ViewModel") }
      .assertTrue { clazz ->
        clazz.name.endsWith("ViewModel") && (clazz.packagee?.name?.contains(".ui") == true)
      }
  }

  /** Verifies that all `*UseCase` classes expose an `execute` or `invoke` entry point. */
  @Test
  public fun `all use cases have execute or invoke method`() {
    frontendScope
      .classes()
      .filter { it.name.endsWith("UseCase") }
      .assertTrue { clazz ->
        clazz.functions().any { func ->
          func.name == "execute" || func.name == "invoke"
        }
      }
  }

  /** Verifies that sealed `WireContract` interfaces declare `Known`, `Unrecognized`, and `fromWireKey`. */
  @Test
  public fun `all sealed WireContract interfaces declare Known enum Unrecognized class and fromWireKey`() {
    frontendScope
      .interfaces()
      .filter { it.hasSealedModifier && it.hasParentInterfaceWithName("WireContract") }
      .assertTrue { iface ->
        val hasKnownEnum = iface.classes().any { it.name == "Known" && it.hasEnumModifier }
        val hasUnrecognized = iface.classes().any { it.name == "Unrecognized" && it.hasDataModifier }
        val hasFromWireKey = iface.objects().any { obj ->
          obj.hasCompanionModifier && obj.functions().any { fn -> fn.name == "fromWireKey" }
        }
        hasKnownEnum && hasUnrecognized && hasFromWireKey
      }
  }

  /** Verifies that frontend code contains no standalone `*ByString` enum lookup maps. */
  @Test
  public fun `no standalone ByString enum lookup maps exist`() {
    frontendScope
      .properties()
      .assertTrue { prop ->
        !prop.name.endsWith("ByString")
      }
  }

  /** Verifies that internal `*Impl` classes reside inside an `.impl` package. */
  @Test
  public fun `internal implementation classes ending with Impl reside in impl package`() {
    frontendScope
      .classes()
      .filter { it.name.endsWith("Impl") && it.hasInternalModifier }
      .assertTrue { clazz ->
        clazz.packagee?.name?.contains(".impl") == true
      }
  }

  /** Verifies that feature `domain` modules do not import `data` or `ui` packages. */
  @Test
  public fun `feature domain code does not import data or ui packages`() {
    frontendScope
      .files
      .filter { it.path.contains("/features/") && it.path.contains("/domain/") }
      .assertTrue { file ->
        file.imports.none { import ->
          (
            !import.name.startsWith("dev.fnc314.aijobtracker.frontend.core.data.") &&
              !import.name.endsWith("Repository") &&
              import.name.contains(".data.")
            ) ||
            import.name.contains(".ui.")
        }
      }
  }

  /** Verifies that all feature `*DataSource` interfaces and implementations are `internal`. */
  @Test
  public fun `all datasource interfaces and implementations are internal`() {
    val classAndIface = frontendScope.classes() + frontendScope.interfaces()
    classAndIface
      .filter { it.name.contains("DataSource") && it.containingFile.path.contains("/features/") }
      .assertTrue { decl ->
        decl.hasInternalModifier
      }
  }

  /** Verifies that public frontend declarations are named for interfaces rather than concrete tools. */
  @Test
  public fun `public declarations do not name a tool`() {
    val baselineFile = File(rootDir, "docs/interface-naming-baseline.md").takeIf { it.exists() }
      ?: File(rootDir, "docs/interface-naming-baseline.txt")
    val baseline = baselineFile
      .readLines()
      .filter { it.isNotBlank() && !it.startsWith("#") }
      .toSet()
    val declarations =
      frontendScope.classes() + frontendScope.interfaces() + frontendScope.objects() + frontendScope.functions() +
        frontendScope.properties()
    val violations = declarations
      .filter { it.hasPublicModifier }
      .filterNot {
        it.containingFile.path.let { p ->
          p.contains(
            "KmpInspector",
          ) || p.contains("/impl/") || p.contains("/build/") || p.contains("/bin/") || p.contains("Test/")
        }
      }
      .filter { namesTool(it.name) }
      .map { "${relPath(it.containingFile.path)}:${it.name}" }
      .filterNot { it in baseline }
    kotlinAssertTrue(
      violations.isEmpty(),
      "Public declarations must be named for the interface, not the tool (Remote/Local/Network): $violations",
    )
  }

  /** Verifies that all Compose `strings.xml` files use indexed format specifiers (`%1$s`, `%1$d`). */
  @Test
  public fun `all composeResources strings xml files use indexed format specifiers`() {
    val frontendDir = File(rootDir, "frontend")
    val stringsFiles = frontendDir.walkTopDown()
      .filter { file ->
        file.isFile &&
          file.name == "strings.xml" &&
          file.path.contains("composeResources") &&
          !file.path.contains("/build/")
      }
      .toList()
    kotlinAssertTrue(stringsFiles.isNotEmpty(), "Expected to find composeResources strings.xml files")
    val unindexedSpecifierRegex = Regex("""%[sd]""")
    val offendingFiles = stringsFiles.filter { unindexedSpecifierRegex.containsMatchIn(it.readText()) }
    kotlinAssertTrue(
      offendingFiles.isEmpty(),
      "Found unindexed %s or %d in Compose string resources (must use %1\$s / %1\$d): ${offendingFiles.map {
        it.path
      }}",
    )
  }

  /** Verifies that all public production declarations in `frontend` have KDoc. */
  @Test
  public fun `all public declarations in frontend have KDoc`() {
    val decls = frontendScope.classes() +
      frontendScope.interfaces() +
      frontendScope.objects() +
      frontendScope.functions() +
      frontendScope.properties()

    decls
      .filter { it.hasPublicModifier }
      .filterNot {
        it.containingFile.path.contains("/test/") ||
          it.containingFile.path.contains("/jvmTest/") ||
          it.containingFile.path.contains("/androidTest/") ||
          it.containingFile.path.contains("/commonTest/") ||
          it.containingFile.path.contains("/build/") ||
          it.containingFile.path.contains("/bin/")
      }
      .filterNot { (it as? KoActualModifierProvider)?.hasActualModifier == true }
      .filterNot { (it as? KoOverrideModifierProvider)?.hasOverrideModifier == true }
      .assertTrue { it.hasKDoc }
  }

  private fun namesTool(name: String): Boolean {
    val substrings = listOf("firestore", "firebase", "gmail", "composio", "kermit", "jpype")
    val tokens = setOf("gcs", "room", "ktor", "notion")
    if (substrings.any { name.lowercase().contains(it) }) {
      return true
    }
    return Regex(
      "[A-Z]+(?=[A-Z][a-z])|[A-Z]?[a-z]+|[A-Z]+|\\d+",
    ).findAll(name).any { it.value.lowercase() in tokens }
  }

  private fun relPath(path: String): String = File(path).normalize().relativeTo(rootDir).path

  /** Ensures Koin DI is isolated to `frontend:features:*:module` and never leaks into `domain`, `data`, or `ui`. */
  @Test
  public fun `feature domain data and ui modules do not depend on koin`() {
    frontendScope
      .files
      .filter { file ->
        val path = file.path.replace('\\', '/')
        path.contains("/frontend/features/") &&
          !path.contains("/build/") &&
          (path.contains("/domain/") || path.contains("/data/") || path.contains("/ui/"))
      }.assertTrue { file ->
        file.imports.none { import -> import.name.startsWith("org.koin") }
      }
  }
}
