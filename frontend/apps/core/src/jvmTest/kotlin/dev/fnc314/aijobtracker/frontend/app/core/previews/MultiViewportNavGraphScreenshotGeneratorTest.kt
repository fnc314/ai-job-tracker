package dev.fnc314.aijobtracker.frontend.app.core.previews

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.AppPreviewSurface
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.PreviewThemeMode
import dev.fnc314.aijobtracker.frontend.core.designsystem.preview.PreviewViewport
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Headless Compose Multiplatform renderer that exports every [NavGraphPreviewCatalog] screen
 * across all [PreviewViewport] and [PreviewThemeMode] combinations into `thumbs/<viewport>/<theme>/`
 * alongside `previews-manifest.json`.
 */
public class MultiViewportNavGraphScreenshotGeneratorTest {
  /**
   * Renders all multi-viewport thumbnails when `-Dnavgraph.render.outputDir=<dir>` is provided.
   */
  @Test
  public fun renderMultiViewportNavGraphScreenshots() {
    val outputDirPath = System.getProperty(OUTPUT_DIR_PROPERTY) ?: return
    val outputDir = File(outputDirPath).apply { mkdirs() }
    val thumbsRoot = File(outputDir, "thumbs").apply { mkdirs() }

    val screenEntriesJson = mutableListOf<String>()

    for (spec in NavGraphPreviewCatalog.entries) {
      val variantEntries = mutableListOf<String>()
      for (viewport in PreviewViewport.entries) {
        val viewportKey = viewport.group.lowercase()
        val themeEntries = mutableListOf<String>()
        for (themeMode in PreviewThemeMode.entries) {
          val themeKey = themeMode.displayName.lowercase()
          val relativePath = "thumbs/$viewportKey/$themeKey/${spec.route}.png"
          val targetFile = File(thumbsRoot, "$viewportKey/$themeKey/${spec.route}.png")
          targetFile.parentFile.mkdirs()

          val pngBytes = renderScreenPng(
            spec = spec,
            viewport = viewport,
            darkTheme = themeMode.isDark,
          )
          targetFile.writeBytes(pngBytes)
          assertTrue(targetFile.length() > 0L, "Rendered PNG should not be empty: $relativePath")
          themeEntries.add("\"$themeKey\": \"$relativePath\"")
        }
        variantEntries.add("\"$viewportKey\": { ${themeEntries.joinToString(", ")} }")
      }
      screenEntriesJson.add(
        "    \"${spec.route}\": { ${variantEntries.joinToString(", ")} }",
      )
    }

    val viewportsJson =
      PreviewViewport.entries.joinToString(",\n") { viewport ->
        val key = viewport.group.lowercase()
        """    "$key": { "label": "${viewport.displayName}", "group": "${viewport.group}", "widthDp": ${viewport.widthDp}, "heightDp": ${viewport.heightDp} }"""
      }

    val manifestJson =
      """
      {
        "schemaVersion": 1,
        "viewports": {
      $viewportsJson
        },
        "screens": {
      ${screenEntriesJson.joinToString(",\n")}
        }
      }
      """.trimIndent()

    File(outputDir, "previews-manifest.json").writeText(manifestJson)
  }

  private fun renderScreenPng(
    spec: NavGraphPreviewSpec,
    viewport: PreviewViewport,
    darkTheme: Boolean,
  ): ByteArray {
    val scene = ImageComposeScene(
      width = viewport.widthDp,
      height = viewport.heightDp,
      density = Density(1f),
    ) {
      AppPreviewSurface(darkTheme = darkTheme) {
        NavGraphPreviewScreen(spec = spec)
      }
    }
    return try {
      val image = scene.render()
      val data = requireNotNull(image.encodeToData(EncodedImageFormat.PNG)) {
        "Failed to encode PNG for ${spec.route} (${viewport.name}, dark=$darkTheme)"
      }
      data.bytes
    } finally {
      scene.close()
    }
  }

  private companion object {
    private const val OUTPUT_DIR_PROPERTY = "navgraph.render.outputDir"
  }
}
