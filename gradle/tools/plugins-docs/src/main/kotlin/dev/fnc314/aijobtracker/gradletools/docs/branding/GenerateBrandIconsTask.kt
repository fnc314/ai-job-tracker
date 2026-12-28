package dev.fnc314.aijobtracker.gradletools.docs.branding

import groovy.json.JsonSlurper
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Gradle task that generates all platform app icon SVGs, PNGs, `.ico`, and `.icns` assets from a
 * single parameterized master SVG and Style Dictionary's resolved `brand-icons.json` manifest.
 */
public abstract class GenerateBrandIconsTask : DefaultTask() {
  /**
   * Parameterized master SVG template (`assets/branding/brand_icon_master.svg`).
   */
  @get:InputFile
  @get:PathSensitive(PathSensitivity.RELATIVE)
  public abstract val masterSvg: RegularFileProperty

  /**
   * Resolved brand icon variant manifest (`design-tokens/build/brand-icons.json`).
   */
  @get:InputFile
  @get:PathSensitive(PathSensitivity.RELATIVE)
  public abstract val tokensJson: RegularFileProperty

  /**
   * Repository root directory used to resolve target platform asset paths.
   */
  @get:Internal
  public abstract val repoRootDir: DirectoryProperty

  /**
   * Primary output directory for generated web icon SVGs (used for Gradle up-to-date tracking).
   */
  @get:OutputDirectory
  public abstract val webIconsDir: DirectoryProperty

  /**
   * Generates all 7 icon variant SVGs and rasterized platform assets.
   */
  @TaskAction
  public fun generate(): Unit {
    val root = repoRootDir.get().asFile
    val template = masterSvg.get().asFile.readText()
    val manifest = parseManifest(tokensJson.get().asFile)
    val webDir = webIconsDir.get().asFile.apply { mkdirs() }

    val settingsDir = File(root, "frontend/features/settings/ui/src/commonMain/composeResources/drawable").apply { mkdirs() }
    val desktopDir = File(root, "frontend/apps/desktop/src/jvmMain/resources/icons").apply { mkdirs() }
    val androidNoDpiDir = File(root, "frontend/apps/android/src/main/res/drawable-nodpi").apply { mkdirs() }
    val iosAssetsDir = File(root, "frontend/apps/ios/iosApp/Assets.xcassets")

    for (variant in manifest) {
      val id = variant["id"] as String
      val svgContent = renderSvg(template, variant)
      val svgFile = File(webDir, "$id.svg")
      svgFile.writeText(svgContent)

      val settingsPng = File(settingsDir, "app_icon_$id.png")
      rasterize(svgFile, settingsPng, SIZE_512)
      settingsPng.copyTo(File(desktopDir, "app_icon_$id.png"), overwrite = true)
      settingsPng.copyTo(File(androidNoDpiDir, "ic_launcher_$id.png"), overwrite = true)

      val iosSet = iosAssetSetName(id)
      val iosDir = File(iosAssetsDir, iosSet)
      if (iosDir.exists()) {
        val iosPngName = if (id == "original") "AppIcon-1024.png" else "${iosSet.removeSuffix(".appiconset")}-1024.png"
        rasterize(svgFile, File(iosDir, iosPngName), SIZE_1024)
      }

      if (id == "original") {
        generateOriginalExtras(root, svgFile, settingsPng, desktopDir)
      }
    }
  }

  private fun generateOriginalExtras(
    root: File,
    originalSvg: File,
    png512: File,
    desktopDir: File,
  ) {
    originalSvg.copyTo(File(root, "assets/branding/brand_icon.svg"), overwrite = true)
    originalSvg.copyTo(
      File(root, "frontend/core/design-system/src/commonMain/resources/drawable/brand_icon_1024.svg"),
      overwrite = true,
    )
    png512.copyTo(File(desktopDir, "icon.png"), overwrite = true)

    val docsDir = File(root, "docs/site")
    val webResDir = File(root, "frontend/apps/web/src/webMain/resources")
    val webTargets = listOf(docsDir, webResDir)

    val tmpDir = temporaryDir.apply { mkdirs() }
    val png16 = File(tmpDir, "icon-16.png").also { rasterize(originalSvg, it, SIZE_16) }
    val png32 = File(tmpDir, "icon-32.png").also { rasterize(originalSvg, it, SIZE_32) }
    val png48 = File(tmpDir, "icon-48.png").also { rasterize(originalSvg, it, SIZE_48) }
    val png128 = File(tmpDir, "icon-128.png").also { rasterize(originalSvg, it, SIZE_128) }
    val png180 = File(tmpDir, "icon-180.png").also { rasterize(originalSvg, it, SIZE_180) }
    val png192 = File(tmpDir, "icon-192.png").also { rasterize(originalSvg, it, SIZE_192) }
    val png256 = File(tmpDir, "icon-256.png").also { rasterize(originalSvg, it, SIZE_256) }

    val icoBytes = packIco(listOf(png16, png32, png48, png256))
    File(desktopDir, "icon.ico").writeBytes(icoBytes)
    webTargets.forEach { dir ->
      File(dir, "favicon.ico").writeBytes(icoBytes)
      png16.copyTo(File(dir, "favicon-16x16.png"), overwrite = true)
      png32.copyTo(File(dir, "favicon-32x32.png"), overwrite = true)
      png180.copyTo(File(dir, "apple-touch-icon.png"), overwrite = true)
      png192.copyTo(File(dir, "android-chrome-192x192.png"), overwrite = true)
      png512.copyTo(File(dir, "android-chrome-512x512.png"), overwrite = true)
    }

    val icnsBytes = packIcns(listOf("ic07" to png128, "ic08" to png256, "ic09" to png512))
    File(desktopDir, "icon.icns").writeBytes(icnsBytes)

    val mipmaps =
      mapOf(
        "mipmap-mdpi" to SIZE_48,
        "mipmap-hdpi" to SIZE_72,
        "mipmap-xhdpi" to SIZE_96,
        "mipmap-xxhdpi" to SIZE_144,
        "mipmap-xxxhdpi" to SIZE_192,
      )
    val androidRes = File(root, "frontend/apps/android/src/main/res")
    mipmaps.forEach { (folder, size) ->
      rasterize(originalSvg, File(androidRes, "$folder/ic_launcher.png"), size)
    }
  }

  private fun rasterize(
    svgFile: File,
    pngFile: File,
    size: Int,
  ) {
    pngFile.parentFile?.mkdirs()
    val process =
      ProcessBuilder(
        "resvg",
        "--width",
        size.toString(),
        "--height",
        size.toString(),
        svgFile.absolutePath,
        pngFile.absolutePath,
      ).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    val exitCode = process.waitFor()
    if (exitCode != 0) {
      throw GradleException("resvg failed ($exitCode) for ${svgFile.name} -> ${pngFile.name}: $output")
    }
  }

  @Suppress("UNCHECKED_CAST")
  private fun renderSvg(
    template: String,
    variant: Map<String, Any?>,
  ): String {
    val bg = variant["background"] as Map<String, Any?>
    val fg = variant["foreground"] as Map<String, Any?>
    val gradients =
      listOf(bg, fg)
        .filter { it["type"] == "gradient" }
        .distinctBy { it["id"] as String }

    val defsBlock =
      if (gradients.isEmpty()) {
        ""
      } else {
        buildString {
          append("  <defs>\n")
          for (g in gradients) {
            append("""    <linearGradient id="${g["id"]}" x1="${g["x1"]}" y1="${g["y1"]}" x2="${g["x2"]}" y2="${g["y2"]}">""" + "\n")
            for (stop in g["stops"] as List<Map<String, Any?>>) {
              append("""      <stop offset="${stop["position"]}" stop-color="${stop["color"]}"/>""" + "\n")
            }
            append("    </linearGradient>\n")
          }
          append("  </defs>\n")
        }
      }

    val bgRect =
      when (bg["type"] as String) {
        "transparent" -> ""
        "color" -> """  <rect width="1024" height="1024" fill="${bg["value"]}"/>""" + "\n"
        "gradient" -> """  <rect width="1024" height="1024" fill="url(#${bg["id"]})"/>""" + "\n"
        else -> error("Unknown background paint type: ${bg["type"]}")
      }

    val fgPaint =
      when (fg["type"] as String) {
        "color" -> fg["value"] as String
        "gradient" -> "url(#${fg["id"]})"
        "transparent" -> "none"
        else -> error("Unknown foreground paint type: ${fg["type"]}")
      }

    return template
      .replace("{{ariaLabel}}", variant["ariaLabel"] as String)
      .replace("{{defs}}", defsBlock)
      .replace("{{bgRect}}", bgRect)
      .replace("{{fg}}", fgPaint)
  }

  private fun iosAssetSetName(id: String): String =
    when (id) {
      "original" -> "AppIcon.appiconset"
      "red_on_black" -> "AppIconRedOnBlack.appiconset"
      "inverted_original" -> "AppIconInvertedOriginal.appiconset"
      "inverted_red" -> "AppIconInvertedRed.appiconset"
      "pride_rainbow_field" -> "AppIconPrideRainbowField.appiconset"
      "pride_rainbow_letters" -> "AppIconPrideRainbowLetters.appiconset"
      "monotone_tintable" -> "AppIconMonotoneTintable.appiconset"
      else -> "AppIcon.appiconset"
    }

  private fun packIco(pngFiles: List<File>): ByteArray {
    val images = pngFiles.map { it.readBytes() }
    val headerSize = 6 + images.size * 16
    val out = ByteArrayOutputStream()
    val dos = DataOutputStream(out)
    // ICONDIR: reserved(2), type=1(2), count(2)
    dos.write(shortLe(0))
    dos.write(shortLe(1))
    dos.write(shortLe(images.size))

    var offset = headerSize
    val sizes = listOf(SIZE_16, SIZE_32, SIZE_48, SIZE_256)
    images.forEachIndexed { index, bytes ->
      val dim = if (sizes[index] >= SIZE_256) 0 else sizes[index]
      dos.writeByte(dim)
      dos.writeByte(dim)
      dos.writeByte(0)
      dos.writeByte(0)
      dos.write(shortLe(1))
      dos.write(shortLe(BITS_PER_PIXEL))
      dos.write(intLe(bytes.size))
      dos.write(intLe(offset))
      offset += bytes.size
    }
    images.forEach { dos.write(it) }
    dos.flush()
    return out.toByteArray()
  }

  private fun packIcns(entries: List<Pair<String, File>>): ByteArray {
    val chunks =
      entries.map { (type, file) ->
        val data = file.readBytes()
        type to data
      }
    val totalLength = 8 + chunks.sumOf { 8 + it.second.size }
    val out = ByteArrayOutputStream(totalLength)
    val dos = DataOutputStream(out)
    dos.writeBytes("icns")
    dos.writeInt(totalLength)
    for ((type, data) in chunks) {
      dos.writeBytes(type)
      dos.writeInt(8 + data.size)
      dos.write(data)
    }
    dos.flush()
    return out.toByteArray()
  }

  private fun shortLe(value: Int): ByteArray =
    ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort()).array()

  private fun intLe(value: Int): ByteArray =
    ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

  @Suppress("UNCHECKED_CAST")
  private fun parseManifest(file: File): List<Map<String, Any?>> {
    val root = JsonSlurper().parse(file) as Map<String, Any?>
    return root["variants"] as List<Map<String, Any?>>
  }

  private companion object {
    private const val SIZE_16: Int = 16
    private const val SIZE_32: Int = 32
    private const val SIZE_48: Int = 48
    private const val SIZE_72: Int = 72
    private const val SIZE_96: Int = 96
    private const val SIZE_128: Int = 128
    private const val SIZE_144: Int = 144
    private const val SIZE_180: Int = 180
    private const val SIZE_192: Int = 192
    private const val SIZE_256: Int = 256
    private const val SIZE_512: Int = 512
    private const val SIZE_1024: Int = 1024
    private const val BITS_PER_PIXEL: Int = 32
  }
}
