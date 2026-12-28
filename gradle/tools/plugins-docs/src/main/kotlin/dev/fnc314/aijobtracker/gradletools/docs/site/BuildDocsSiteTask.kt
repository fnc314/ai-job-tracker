package dev.fnc314.aijobtracker.gradletools.docs.site

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Gradle task that assembles the complete static documentation site for GitHub Pages.
 */
internal abstract class BuildDocsSiteTask : DefaultTask() {
  /**
   * Repository root directory.
   */
  @get:Internal
  internal abstract val repoRoot: DirectoryProperty

  /**
   * Target output directory for the assembled static site (default: `build/gh-pages`).
   */
  @get:OutputDirectory
  internal abstract val outputDir: DirectoryProperty

  /**
   * Custom CNAME domain (default: `ai-job-tracker.fnc314.dev`).
   */
  @get:Input
  internal abstract val domain: Property<String>

  /**
   * Directory containing `nav-graph.json` / `nav-graph-inferred.json` and `thumbs/`.
   */
  @get:Internal
  internal abstract val navgraphDir: DirectoryProperty

  /**
   * Assembles all static pages, assets, Dokka docs, dependency report, changelog, and navgraph.
   */
  @TaskAction
  internal fun buildSite() {
    val root = repoRoot.get().asFile.canonicalFile
    val out = outputDir.get().asFile.canonicalFile
    val siteDomain = domain.get()
    val navDir = navgraphDir.get().asFile.canonicalFile

    logger.lifecycle("Building public documentation site into $out...")
    if (out.exists()) {
      out.deleteRecursively()
    }
    out.mkdirs()

    val version = detectCurrentGitVersion(root)
    val tomlVersions = VersionCatalogDependencyReport.readVersions(File(root, "gradle/libs.versions.toml"))

    copyAssetsAndTokens(root, out)
    renderLandingPage(root, out, version)
    renderReadmePage(root, out, version, tomlVersions)
    copyRepoAssets(root, out)
    copyDokkaDocs(root, out, version)
    renderMiseTasks(root, out, version)
    renderDependenciesPage(root, out, version)
    renderChangelogPage(root, out, version)
    renderNavgraphPage(root, navDir, out, version)
    writeDomainFiles(out, siteDomain)

    val disabledDokkaLinks = disableMissingDokkaLinks(out)
    if (disabledDokkaLinks > 0) {
      logger.lifecycle("Disabled $disabledDokkaLinks Dokka links whose page targets are missing")
    }

    val brokenLinks = findBrokenLocalLinks(out)
    check(brokenLinks.isEmpty()) {
      "Generated site contains ${brokenLinks.size} broken local links:\n" +
        brokenLinks.take(20).joinToString("\n")
    }

    logger.lifecycle("Successfully assembled public site at $out")
  }

  private fun detectCurrentGitVersion(root: File): String =
    runCatching {
      val proc =
        ProcessBuilder("git", "tag", "--no-column", "--merged", "HEAD", "-l", "version/*")
          .directory(root)
          .redirectErrorStream(true)
          .start()
      val output = proc.inputStream.bufferedReader().readText()
      proc.waitFor()
      val tags =
        output
          .lines()
          .map { it.trim().removePrefix("version/") }
          .filter { it.isNotEmpty() }
      if (tags.isEmpty()) {
        "version/2.0.0"
      } else {
        val sorted =
          tags.sortedWith { a, b ->
            val pa = a.split('.').map { Regex("^\\d+").find(it)?.value?.toIntOrNull() ?: 0 }
            val pb = b.split('.').map { Regex("^\\d+").find(it)?.value?.toIntOrNull() ?: 0 }
            val maxLen = maxOf(pa.size, pb.size)
            for (i in 0 until maxLen) {
              val va = pa.getOrElse(i) { 0 }
              val vb = pb.getOrElse(i) { 0 }
              if (va != vb) return@sortedWith va.compareTo(vb)
            }
            0
          }
        "version/${sorted.last()}"
      }
    }.getOrDefault("version/2.0.0")

  private fun copyAssetsAndTokens(
    root: File,
    out: File,
  ) {
    val cssDest = File(out, "css").apply { mkdirs() }
    val cssSrc = File(root, "docs/site/css/material3-tokens.css")
    if (cssSrc.exists()) {
      cssSrc.copyTo(File(cssDest, "material3-tokens.css"), overwrite = true)
    }

    for (assetName in listOf(
      "favicon.svg",
      "favicon.ico",
      "favicon-16x16.png",
      "favicon-32x32.png",
      "apple-touch-icon.png",
      "android-chrome-192x192.png",
      "android-chrome-512x512.png",
      "android-chrome-maskable-512x512.png",
      "site.webmanifest",
    )) {
      val primary = File(root, "docs/site/$assetName")
      val fallback = File(root, "frontend/apps/web/src/webMain/resources/$assetName")
      val src = if (primary.exists()) primary else fallback
      if (src.exists()) {
        src.copyTo(File(out, assetName), overwrite = true)
      }
    }
  }

  private fun renderLandingPage(
    root: File,
    out: File,
    version: String,
  ) {
    val template = File(root, "docs/site/templates/landing.html")
    if (template.exists()) {
      val content = template.readText().replace("{{VERSION}}", version)
      File(out, "index.html").writeText(content)
    }
  }

  private fun renderReadmePage(
    root: File,
    out: File,
    version: String,
    tomlVersions: Map<String, String>,
  ) {
    val readmeFile = File(root, "README.md")
    if (!readmeFile.exists()) return

    var readmeMd = readmeFile.readText().replace("src=\"assets/", "src=\"../assets/")
    tomlVersions["kotlin"]?.let { kotlinVer ->
      readmeMd = readmeMd.replace(Regex("Kotlin-[0-9A-Za-z._-]+-7F52FF"), "Kotlin-$kotlinVer-7F52FF")
    }
    tomlVersions["compose-multiplatform"]?.let { composeVer ->
      readmeMd =
        readmeMd.replace(
          Regex("Compose_Multiplatform-[0-9A-Za-z._-]+-4285F4"),
          "Compose_Multiplatform-$composeVer-4285F4",
        )
    }

    val readmeHtml = SiteMarkdownRenderer.convertMarkdownToSimpleHtml(readmeMd, GITHUB_REPOSITORY_URL)
    val wrapped =
      wrapWithMaterialLayout(
        title = "System Architecture & Overview",
        bodyContent = readmeHtml,
        basePrefix = "../",
        version = version,
        currentNav = "readme",
      )
    val dest = File(out, "readme").apply { mkdirs() }
    File(dest, "index.html").writeText(wrapped)
  }

  private fun copyRepoAssets(
    root: File,
    out: File,
  ) {
    val assetsSrc = File(root, "assets")
    if (assetsSrc.exists()) {
      assetsSrc.copyRecursively(File(out, "assets"), overwrite = true)
    }
  }

  private fun copyDokkaDocs(
    root: File,
    out: File,
    version: String,
  ) {
    val dokkaSrc = File(root, "dokka")
    val dokkaDest = File(out, "dokka")
    if (dokkaSrc.exists() && File(dokkaSrc, "index.html").exists()) {
      dokkaSrc.copyRecursively(dokkaDest, overwrite = true)
      val brandSvg = File(root, "docs/site/favicon.svg")
      val brandIco = File(root, "docs/site/favicon.ico")
      val brandApple = File(root, "docs/site/apple-touch-icon.png")

      if (brandSvg.exists()) {
        dokkaDest.walkTopDown().filter { it.isDirectory && it.name == "images" }.forEach { imgDir ->
          brandSvg.copyTo(File(imgDir, "logo-icon.svg"), overwrite = true)
          brandSvg.copyTo(File(imgDir, "favicon.svg"), overwrite = true)
          if (brandIco.exists()) brandIco.copyTo(File(imgDir, "favicon.ico"), overwrite = true)
          if (brandApple.exists()) brandApple.copyTo(File(imgDir, "apple-touch-icon.png"), overwrite = true)
        }
      }

      val pathToRootRegex = Regex("var pathToRoot = \"([^\"]*)\";")
      val logoLinkRegex = Regex("<link href=\"[^\"]*images/logo-icon\\.svg\" rel=\"icon\" type=\"image/svg\">")
      dokkaDest.walkTopDown().filter { it.isFile && it.extension == "html" }.forEach { htmlFile ->
        var content = htmlFile.readText()
        if (content.contains("images/logo-icon.svg")) {
          val prefix = pathToRootRegex.find(content)?.groupValues?.get(1).orEmpty()
          val tags = mutableListOf("<link rel=\"icon\" type=\"image/svg+xml\" href=\"${prefix}images/logo-icon.svg\">")
          if (brandIco.exists()) {
            tags.add("<link rel=\"alternate icon\" type=\"image/x-icon\" href=\"${prefix}images/favicon.ico\">")
          }
          if (brandApple.exists()) {
            tags.add("<link rel=\"apple-touch-icon\" href=\"${prefix}images/apple-touch-icon.png\">")
          }
          content = logoLinkRegex.replace(content, tags.joinToString("\n    "))
          htmlFile.writeText(content)
        }
      }
    } else {
      dokkaDest.mkdirs()
      val placeholder =
        wrapWithMaterialLayout(
          title = "Dokka Documentation",
          bodyContent =
            "<h1>Dokka Documentation</h1>" +
              "<p>Run <code>mise run docs:generate</code> to populate the full multiplatform KDocs.</p>",
          basePrefix = "../",
          version = version,
          currentNav = "dokka",
        )
      File(dokkaDest, "index.html").writeText(placeholder)
    }
  }

  private fun renderMiseTasks(
    root: File,
    out: File,
    version: String,
  ) {
    val tasksSrc = File(root, "docs/mise")
    val tasksDest = File(out, "tasks").apply { mkdirs() }
    val taskFiles =
      if (tasksSrc.exists()) {
        tasksSrc.listFiles { file -> file.isFile && file.extension == "md" }?.sortedBy { it.name }.orEmpty()
      } else {
        emptyList()
      }

    val indexItems = mutableListOf<String>()
    for (tf in taskFiles) {
      val stem = tf.nameWithoutExtension
      val htmlBody = SiteMarkdownRenderer.convertMarkdownToSimpleHtml(tf.readText(), GITHUB_REPOSITORY_URL)
      val taskOut =
        wrapWithMaterialLayout(
          title = "Task: $stem",
          bodyContent = htmlBody,
          basePrefix = "../",
          version = version,
          currentNav = "tasks",
        )
      File(tasksDest, "$stem.html").writeText(taskOut)
      val escapedStem = SiteMarkdownRenderer.escapeHtml(stem)
      indexItems.add("<li><a href=\"$escapedStem.html\"><strong>$escapedStem</strong></a></li>")
    }

    val catalogBody =
      """
      <h1>Mise Task Catalog</h1>
      <p>The workspace uses <strong>Mise</strong> for unified task automation across all subprojects, build tools, tests, and cloud deployments.</p>
      <h2>All Registered Tasks (${taskFiles.size})</h2>
      <ul>
      ${indexItems.joinToString("\n")}
      </ul>
      """.trimIndent()
    val indexHtml =
      wrapWithMaterialLayout(
        title = "Task Catalog",
        bodyContent = catalogBody,
        basePrefix = "../",
        version = version,
        currentNav = "tasks",
      )
    File(tasksDest, "index.html").writeText(indexHtml)
  }

  private fun renderDependenciesPage(
    root: File,
    out: File,
    version: String,
  ) {
    val dest = File(out, "dependencies").apply { mkdirs() }
    val body = VersionCatalogDependencyReport.renderDependenciesHtml(root)
    val wrapped =
      wrapWithMaterialLayout(
        title = "Used Dependencies",
        bodyContent = body,
        basePrefix = "../",
        version = version,
        currentNav = "dependencies",
      )
    File(dest, "index.html").writeText(wrapped)
  }

  private fun renderChangelogPage(
    root: File,
    out: File,
    version: String,
  ) {
    val changelogSrc = File(root, "CHANGELOG.md")
    val changelogDest = File(out, "changelog").apply { mkdirs() }
    val body =
      if (changelogSrc.exists()) {
        val md = changelogSrc.readText()
        ChangelogRenderer.validateChangelogRelease(md, version)
        ChangelogRenderer.renderChangelogHtml(md)
      } else {
        "<h1>Release Changelog</h1><p>No CHANGELOG.md found.</p>"
      }
    val wrapped =
      wrapWithMaterialLayout(
        title = "Release Changelog",
        bodyContent = body,
        basePrefix = "../",
        version = version,
        currentNav = "changelog",
      )
    File(changelogDest, "index.html").writeText(wrapped)
  }

  private fun renderNavgraphPage(
    root: File,
    navDir: File,
    out: File,
    version: String,
  ) {
    val navDest = File(out, "navgraph").apply { mkdirs() }
    val candidates = listOf("nav-graph.json", "nav-graph-inferred.json")
    val primaryJson = candidates.map { File(navDir, it) }.firstOrNull { it.exists() }
    val fallbackDir = File(root, "frontend/apps/android/build/navgraph")
    val jsonFile = primaryJson ?: candidates.map { File(fallbackDir, it) }.firstOrNull { it.exists() }
    val sourceDir = jsonFile?.parentFile ?: navDir

    if (jsonFile == null || !jsonFile.exists()) {
      val placeholder =
        wrapWithMaterialLayout(
          title = "Navigation Graph & Screen Gallery",
          bodyContent =
            "<h1>Navigation Graph &amp; Screen Gallery</h1>" +
              "<p>Run <code>./gradlew :exportNavGraphAssets</code> to generate " +
              "<code>nav-graph.json</code> and rendered Compose screen thumbnails.</p>",
          basePrefix = "../",
          version = version,
          currentNav = "navgraph",
        )
      File(navDest, "index.html").writeText(placeholder)
      return
    }

    jsonFile.copyTo(File(navDest, jsonFile.name), overwrite = true)
    if (jsonFile.name != "nav-graph-inferred.json") {
      jsonFile.copyTo(File(navDest, "nav-graph-inferred.json"), overwrite = true)
    }

    val manifestSrc = File(sourceDir, "previews-manifest.json")
    val hasManifest = manifestSrc.exists()
    if (hasManifest) {
      manifestSrc.copyTo(File(navDest, "previews-manifest.json"), overwrite = true)
    }

    val thumbsSrc = File(sourceDir, "thumbs")
    val thumbsDest = File(navDest, "thumbs").apply { mkdirs() }
    if (thumbsSrc.exists()) {
      thumbsSrc.walkTopDown().filter { it.isFile && it.extension == "png" }.forEach { png ->
        val rel = png.relativeTo(thumbsSrc)
        val target = File(thumbsDest, rel.path)
        target.parentFile?.mkdirs()
        png.copyTo(target, overwrite = true)
      }
    }

    val rawJson = jsonFile.readText()
    val nodes = extractJsonArrayObjects(rawJson, "nodes")
    val edges = extractJsonArrayObjects(rawJson, "edges")

    val mmdLines = mutableListOf("flowchart TD")
    val nodeIdMap = mutableMapOf<String, String>()
    nodes.forEachIndexed { idx, nodeJson ->
      val nid = "N$idx"
      val id = extractJsonString(nodeJson, "id").orEmpty()
      val route = extractJsonString(nodeJson, "route") ?: id.substringAfterLast('.')
      val safeRoute = route.replace("\"", "'")
      nodeIdMap[id] = nid
      if (route.contains("JobApplicationList")) {
        mmdLines.add("    $nid[\"★ $safeRoute (Root)\"]")
      } else {
        mmdLines.add("    $nid[\"$safeRoute\"]")
      }
    }

    for (edgeJson in edges) {
      val src = nodeIdMap[extractJsonString(edgeJson, "from").orEmpty()]
      val dst = nodeIdMap[extractJsonString(edgeJson, "to").orEmpty()]
      val label = extractJsonString(edgeJson, "label").orEmpty().replace("\"", "'")
      if (src != null && dst != null) {
        if (label.isNotEmpty()) {
          mmdLines.add("    $src -->|\"$label\"| $dst")
        } else {
          mmdLines.add("    $src --> $dst")
        }
      }
    }

    val cardsHtml =
      nodes.joinToString("") { nodeJson ->
        val route = extractJsonString(nodeJson, "route").orEmpty()
        val isRoot = route.contains("JobApplicationList")
        val previewName = extractFirstPreviewName(nodeJson) ?: route.replace("Key", "Preview")
        val legacyThumbName = "${route}_$previewName.png"
        val legacyThumbFile = File(thumbsDest, legacyThumbName)
        val multiThumbDefault = File(thumbsDest, "compact/light/$route.png")
        val badgeHtml = if (isRoot) "<span class=\"badge\">ROOT</span>" else ""
        val escapedRoute = SiteMarkdownRenderer.escapeHtml(route)
        val initialSrc =
          when {
            multiThumbDefault.exists() -> "thumbs/compact/light/$escapedRoute.png"
            legacyThumbFile.exists() -> "thumbs/${SiteMarkdownRenderer.escapeHtml(legacyThumbName)}"
            else -> ""
          }
        val legacyAttr =
          if (legacyThumbFile.exists()) {
            "thumbs/${SiteMarkdownRenderer.escapeHtml(legacyThumbName)}"
          } else {
            ""
          }
        val imgHtml =
          if (initialSrc.isNotEmpty()) {
            """
            <div class="navgraph-viewport-stage">
              <div class="navgraph-viewport-frame" data-route="$escapedRoute" data-legacy-src="$legacyAttr">
                <a class="navgraph-thumb-link" href="$initialSrc" target="_blank" rel="noopener">
                  <img class="navgraph-thumb-img" src="$initialSrc" alt="$escapedRoute" loading="lazy" />
                </a>
                <div class="navgraph-resize-handle navgraph-resize-x" data-resize="x" aria-hidden="true" title="Drag horizontally to resize width"></div>
                <div class="navgraph-resize-handle navgraph-resize-y" data-resize="y" aria-hidden="true" title="Drag vertically to resize height"></div>
                <div class="navgraph-resize-handle navgraph-resize-xy" data-resize="xy" aria-hidden="true" title="Drag corner to resize width and height"></div>
              </div>
            </div>
            """.trimIndent()
          } else {
            "<p><em>No preview rendered</em></p>"
          }
        "<div class=\"navgraph-card\"><div>$badgeHtml<h3>$escapedRoute</h3></div>$imgHtml</div>"
      }

    val manifestLinkHtml =
      if (hasManifest) {
        " <a href=\"previews-manifest.json\">Download previews-manifest.json</a>"
      } else {
        ""
      }

    val viewerScript = buildNavgraphViewerScript(hasMultiViewport = hasManifest)

    val bodyHtml =
      """
      <h1>Navigation Graph &amp; Screen Gallery</h1>
      <div class="navgraph-meta">
        <span class="badge">${nodes.size} Destinations</span>
        <span class="badge">${edges.size} Navigation Edges</span>
        <a href="nav-graph-inferred.json">Download nav-graph-inferred.json</a>$manifestLinkHtml
      </div>
      <h2>Flowchart Topology</h2>
      <pre class="mermaid">
      ${SiteMarkdownRenderer.escapeHtml(mmdLines.joinToString("\n"))}
      </pre>
      <h2>Rendered Compose Screens</h2>
      <div class="navgraph-controls" role="region" aria-label="Viewport preview controls">
        <label class="navgraph-control-group">
          <span>Viewport</span>
          <select id="navgraph-viewport-select" aria-label="Viewport size preset">
            <option value="compact" selected>Compact (412 &times; 915)</option>
            <option value="medium">Medium (700 &times; 840)</option>
            <option value="expanded">Expanded (1280 &times; 800)</option>
            <option value="desktop">Desktop / Web (1440 &times; 900)</option>
            <option value="freeform">Freeform (Drag to Resize)</option>
          </select>
        </label>
        <label class="navgraph-control-group">
          <span>Theme</span>
          <select id="navgraph-theme-select" aria-label="Preview color theme">
            <option value="light">Light</option>
            <option value="dark">Dark</option>
          </select>
        </label>
        <div class="navgraph-dim-inputs" aria-label="Viewport dimensions in dp">
          <label class="navgraph-control-group">
            <span>W (dp)</span>
            <input id="navgraph-width-input" type="number" inputmode="numeric" min="320" max="1600" step="10" value="412" aria-label="Viewport width in dp" />
          </label>
          <span class="navgraph-dim-sep" aria-hidden="true">&times;</span>
          <label class="navgraph-control-group">
            <span>H (dp)</span>
            <input id="navgraph-height-input" type="number" inputmode="numeric" min="480" max="1200" step="10" value="915" aria-label="Viewport height in dp" />
          </label>
        </div>
        <span id="navgraph-active-tier" class="badge" aria-live="polite">Compact • Light</span>
      </div>
      <div id="navgraph-grid" class="navgraph-grid" data-mode="compact">
      $cardsHtml
      </div>
      $viewerScript
      """.trimIndent()

    val wrapped =
      wrapWithMaterialLayout(
        title = "Navigation Graph & Screen Gallery",
        bodyContent = bodyHtml,
        basePrefix = "../",
        version = version,
        currentNav = "navgraph",
      )
    File(navDest, "index.html").writeText(wrapped)
  }

  private fun buildNavgraphViewerScript(hasMultiViewport: Boolean): String =
    """
    <script>
      (function () {
        const PRESETS = {
          compact:  { label: 'Compact',       w: 412,  h: 915 },
          medium:   { label: 'Medium',        w: 700,  h: 840 },
          expanded: { label: 'Expanded',      w: 1280, h: 800 },
          desktop:  { label: 'Desktop / Web', w: 1440, h: 900 }
        };
        const HAS_MULTI = $hasMultiViewport;
        const MIN_W = 320, MAX_W = 1600, MIN_H = 480, MAX_H = 1200;
        const DISPLAY_SCALE = 0.63;

        const grid = document.getElementById('navgraph-grid');
        const viewportSelect = document.getElementById('navgraph-viewport-select');
        const themeSelect = document.getElementById('navgraph-theme-select');
        const widthInput = document.getElementById('navgraph-width-input');
        const heightInput = document.getElementById('navgraph-height-input');
        const tierBadge = document.getElementById('navgraph-active-tier');
        if (!grid || !viewportSelect || !themeSelect || !widthInput || !heightInput) return;

        let mode = 'compact';
        let currentW = PRESETS.compact.w;
        let currentH = PRESETS.compact.h;
        let currentTheme = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
        themeSelect.value = currentTheme;

        function clamp(val, min, max) {
          return Math.max(min, Math.min(max, Math.round(val)));
        }

        function resolveTier(widthDp) {
          if (widthDp < 600) return 'compact';
          if (widthDp < 840) return 'medium';
          if (widthDp < 1280) return 'expanded';
          return 'desktop';
        }

        function updateView() {
          const tier = mode === 'freeform' ? resolveTier(currentW) : mode;
          grid.dataset.mode = mode;
          const renderW = Math.round(currentW * DISPLAY_SCALE);
          const renderH = Math.round(currentH * DISPLAY_SCALE);
          grid.style.setProperty('--vp-render-w', renderW + 'px');
          grid.style.setProperty('--vp-render-h', renderH + 'px');

          widthInput.value = String(currentW);
          heightInput.value = String(currentH);

          const tierLabel = PRESETS[tier] ? PRESETS[tier].label : tier;
          const themeLabel = currentTheme === 'dark' ? 'Dark' : 'Light';
          if (tierBadge) {
            tierBadge.textContent = (mode === 'freeform' ? 'Freeform → ' : '') + tierLabel + ' • ' + themeLabel + ' (' + currentW + '×' + currentH + ' dp)';
          }

          const frames = grid.querySelectorAll('.navgraph-viewport-frame');
          frames.forEach(function (frame) {
            const route = frame.dataset.route;
            const legacySrc = frame.dataset.legacySrc;
            const img = frame.querySelector('img.navgraph-thumb-img');
            const link = frame.querySelector('a.navgraph-thumb-link');
            if (!img || !route) return;
            const nextSrc = HAS_MULTI ? ('thumbs/' + tier + '/' + currentTheme + '/' + route + '.png') : legacySrc;
            if (nextSrc && img.getAttribute('src') !== nextSrc) {
              img.setAttribute('src', nextSrc);
              if (link) link.setAttribute('href', nextSrc);
            }
          });
        }

        viewportSelect.addEventListener('change', function () {
          mode = viewportSelect.value;
          if (mode === 'freeform') {
            currentW = PRESETS.medium.w;
            currentH = PRESETS.medium.h;
          } else if (PRESETS[mode]) {
            currentW = PRESETS[mode].w;
            currentH = PRESETS[mode].h;
          }
          updateView();
        });

        themeSelect.addEventListener('change', function () {
          currentTheme = themeSelect.value;
          updateView();
        });

        function onDimensionInput() {
          const w = parseInt(widthInput.value, 10);
          const h = parseInt(heightInput.value, 10);
          if (!Number.isNaN(w)) currentW = clamp(w, MIN_W, MAX_W);
          if (!Number.isNaN(h)) currentH = clamp(h, MIN_H, MAX_H);
          mode = 'freeform';
          viewportSelect.value = 'freeform';
          updateView();
        }

        widthInput.addEventListener('change', onDimensionInput);
        heightInput.addEventListener('change', onDimensionInput);

        grid.addEventListener('pointerdown', function (e) {
          const handle = e.target.closest('.navgraph-resize-handle');
          if (!handle || mode !== 'freeform') return;
          e.preventDefault();
          const axis = handle.dataset.resize;
          const startX = e.clientX;
          const startY = e.clientY;
          const startW = currentW;
          const startH = currentH;
          handle.setPointerCapture(e.pointerId);
          grid.classList.add('is-dragging');

          function onMove(ev) {
            if (axis === 'x' || axis === 'xy') {
              currentW = clamp(startW + (ev.clientX - startX) / DISPLAY_SCALE, MIN_W, MAX_W);
            }
            if (axis === 'y' || axis === 'xy') {
              currentH = clamp(startH + (ev.clientY - startY) / DISPLAY_SCALE, MIN_H, MAX_H);
            }
            updateView();
          }

          function onUp(ev) {
            handle.releasePointerCapture(ev.pointerId);
            grid.classList.remove('is-dragging');
            handle.removeEventListener('pointermove', onMove);
            handle.removeEventListener('pointerup', onUp);
            handle.removeEventListener('pointercancel', onUp);
          }

          handle.addEventListener('pointermove', onMove);
          handle.addEventListener('pointerup', onUp);
          handle.addEventListener('pointercancel', onUp);
        });

        updateView();
      })();
    </script>
    """.trimIndent()

  private fun writeDomainFiles(
    out: File,
    siteDomain: String,
  ) {
    if (siteDomain.isNotBlank()) {
      File(out, "CNAME").writeText("$siteDomain\n")
    }
    File(out, ".nojekyll").createNewFile()
  }

  private fun disableMissingDokkaLinks(siteRoot: File): Int {
    val dokkaRoot = File(siteRoot, "dokka")
    if (!dokkaRoot.isDirectory) return 0
    val anchorRegex = Regex("<a\\s+([^>]*href\\s*=\\s*\"([^\"]+)\"[^>]*)>", RegexOption.IGNORE_CASE)
    val hrefAttrRegex = Regex("\\s+href\\s*=\\s*\"[^\"]+\"", RegexOption.IGNORE_CASE)
    var count = 0
    dokkaRoot.walkTopDown().filter { it.isFile && it.extension == "html" }.forEach { htmlFile ->
      val content = htmlFile.readText()
      var changed = false
      val updated =
        anchorRegex.replace(content) { match ->
          val href = match.groupValues[2]
          if (isMissingSiteTarget(siteRoot, htmlFile, href)) {
            changed = true
            count++
            "<a ${hrefAttrRegex.replace(match.groupValues[1], "")} aria-disabled=\"true\">"
          } else {
            match.value
          }
        }
      if (changed) {
        htmlFile.writeText(updated)
      }
    }
    return count
  }

  private fun findBrokenLocalLinks(siteRoot: File): List<String> {
    val linkRegex = Regex("(?:href|src)\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    val broken = mutableListOf<String>()
    siteRoot.walkTopDown().filter { it.isFile && it.extension == "html" }.forEach { htmlFile ->
      val relPath = htmlFile.relativeTo(siteRoot).invariantSeparatorsPath
      if (relPath.startsWith("dokka/")) return@forEach
      val content = htmlFile.readText()
      for (match in linkRegex.findAll(content)) {
        val target = match.groupValues[1]
        if (isMissingSiteTarget(siteRoot, htmlFile, target)) {
          broken.add("$relPath -> $target")
        }
      }
    }
    return broken
  }

  private fun isMissingSiteTarget(
    siteRoot: File,
    htmlFile: File,
    targetUrl: String,
  ): Boolean {
    val parsed = runCatching { URI(targetUrl) }.getOrNull() ?: return false
    if (parsed.scheme != null || parsed.authority != null) return false
    val decodedPath = URLDecoder.decode(parsed.path.orEmpty(), StandardCharsets.UTF_8)
    val resolved =
      when {
        decodedPath.isEmpty() -> htmlFile.canonicalFile
        decodedPath.startsWith("/") -> File(siteRoot, decodedPath.trimStart('/')).canonicalFile
        else -> File(htmlFile.parentFile, decodedPath).canonicalFile
      }
    if (!resolved.path.startsWith(siteRoot.canonicalPath)) return true
    val finalTarget = if (resolved.isDirectory) File(resolved, "index.html") else resolved
    return !finalTarget.exists()
  }

  private fun extractJsonArrayObjects(
    json: String,
    arrayKey: String,
  ): List<String> {
    val keyIdx = json.indexOf("\"$arrayKey\"")
    if (keyIdx < 0) return emptyList()
    val startBracket = json.indexOf('[', keyIdx)
    if (startBracket < 0) return emptyList()

    val objects = mutableListOf<String>()
    var depth = 0
    var inString = false
    var escaped = false
    var objStart = -1

    for (i in (startBracket + 1) until json.length) {
      val ch = json[i]
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\' && inString) {
        escaped = true
        continue
      }
      if (ch == '"') {
        inString = !inString
        continue
      }
      if (inString) continue

      when (ch) {
        '{' -> {
          if (depth == 0) objStart = i
          depth++
        }
        '}' -> {
          depth--
          if (depth == 0 && objStart >= 0) {
            objects.add(json.substring(objStart, i + 1))
            objStart = -1
          }
        }
        ']' -> if (depth == 0) break
      }
    }
    return objects
  }

  private fun extractJsonString(
    objJson: String,
    key: String,
  ): String? {
    val match = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(objJson)
    return match?.groupValues?.get(1)
  }

  private fun extractFirstPreviewName(nodeJson: String): String? {
    val match = Regex("\"previewName\"\\s*:\\s*\"([^\"]*)\"").find(nodeJson)
    return match?.groupValues?.get(1)
  }

  private fun wrapWithMaterialLayout(
    title: String,
    bodyContent: String,
    basePrefix: String,
    version: String,
    currentNav: String = "",
  ): String =
    """
    <!DOCTYPE html>
    <html lang="en">
    <head>
      <meta charset="UTF-8">
      <meta name="viewport" content="width=device-width, initial-scale=1.0">
      <title>${SiteMarkdownRenderer.escapeHtml(title)} - AI Job Tracker</title>
      <link rel="icon" type="image/svg+xml" href="${basePrefix}favicon.svg">
      <link rel="alternate icon" type="image/x-icon" href="${basePrefix}favicon.ico">
      <link rel="stylesheet" href="${basePrefix}css/material3-tokens.css">
      <link rel="preconnect" href="https://fonts.googleapis.com">
      <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
      <link href="https://fonts.googleapis.com/css2?family=Inconsolata:wght@400;600;700&display=swap" rel="stylesheet">
      <style>
        * { box-sizing: border-box; margin: 0; padding: 0; }
        body {
          font-family: var(--md-sys-font-body);
          background-color: var(--md-sys-color-background);
          color: var(--md-sys-color-on-background);
          line-height: 1.6;
        }
        header.app-bar {
          display: flex;
          justify-content: space-between;
          align-items: center;
          padding: 1rem 2rem;
          background-color: var(--md-sys-color-surface-container);
          border-bottom: 1px solid var(--md-sys-color-outline-variant);
          position: sticky;
          top: 0;
          z-index: 100;
        }
        .brand {
          display: flex;
          align-items: center;
          gap: 0.75rem;
          font-family: var(--md-sys-font-heading);
          font-weight: 700;
          font-size: 1.25rem;
          color: var(--md-sys-color-primary);
          text-decoration: none;
        }
        .badge {
          display: inline-block;
          padding: 0.2rem 0.6rem;
          border-radius: var(--md-sys-shape-corner-full);
          font-size: 0.75rem;
          font-weight: 600;
          font-family: var(--md-sys-font-code);
          background-color: var(--md-sys-color-primary-container);
          color: var(--md-sys-color-on-primary-container);
        }
        nav.app-nav {
          display: flex;
          align-items: center;
          gap: 1.25rem;
        }
        nav.app-nav a {
          color: var(--md-sys-color-on-surface);
          text-decoration: none;
          font-weight: 500;
          font-size: 0.95rem;
        }
        nav.app-nav a:hover, nav.app-nav a.active {
          color: var(--md-sys-color-primary);
        }
        .theme-toggle {
          background: none;
          border: 1px solid var(--md-sys-color-outline-variant);
          color: var(--md-sys-color-on-surface);
          padding: 0.4rem 0.8rem;
          border-radius: var(--md-sys-shape-corner-small);
          cursor: pointer;
          font-family: var(--md-sys-font-code);
          font-size: 0.85rem;
        }
        main.doc-content {
          max-width: 980px;
          margin: 2rem auto 4rem;
          padding: 2.5rem;
          background-color: var(--md-sys-color-surface-container-lowest);
          border: 1px solid var(--md-sys-color-outline-variant);
          border-radius: var(--md-sys-shape-corner-medium);
          box-shadow: var(--md-sys-elevation-1);
        }
        main.doc-content h1, main.doc-content h2, main.doc-content h3 {
          font-family: var(--md-sys-font-heading);
          color: var(--md-sys-color-primary);
          margin-top: 1.5rem;
          margin-bottom: 0.75rem;
        }
        main.doc-content h1 { font-size: 2.2rem; border-bottom: 1px solid var(--md-sys-color-outline-variant); padding-bottom: 0.5rem; }
        main.doc-content h2 { font-size: 1.6rem; border-bottom: 1px solid var(--md-sys-color-outline-variant); padding-bottom: 0.35rem; }
        main.doc-content h3 { font-size: 1.25rem; }
        main.doc-content p { margin-bottom: 1rem; color: var(--md-sys-color-on-surface); }
        main.doc-content ul { margin-left: 2rem; margin-bottom: 1rem; }
        main.doc-content li { margin-bottom: 0.35rem; }
        main.doc-content a { color: var(--md-sys-color-primary); text-decoration: underline; }
        main.doc-content pre {
          background-color: var(--md-sys-color-surface-container);
          padding: 1rem;
          border-radius: var(--md-sys-shape-corner-small);
          border: 1px solid var(--md-sys-color-outline-variant);
          overflow-x: auto;
          margin: 1rem 0;
          font-family: var(--md-sys-font-code);
          font-size: 0.9rem;
        }
        main.doc-content code {
          font-family: var(--md-sys-font-code);
          background-color: var(--md-sys-color-surface-container);
          padding: 0.15rem 0.35rem;
          border-radius: 4px;
          font-size: 0.9em;
        }
        main.doc-content pre code { background: none; padding: 0; }
        main.doc-content hr {
          border: none;
          border-top: 1px solid var(--md-sys-color-outline-variant);
          margin: 2rem 0;
        }
        .table-container {
          width: 100%;
          overflow-x: auto;
          margin: 1.5rem 0;
          border: 1px solid var(--md-sys-color-outline-variant);
          border-radius: var(--md-sys-shape-corner-small);
        }
        main.doc-content table {
          width: 100%;
          border-collapse: collapse;
          font-size: 0.95rem;
          text-align: left;
        }
        main.doc-content th, main.doc-content td {
          padding: 0.75rem 1rem;
          border-bottom: 1px solid var(--md-sys-color-outline-variant);
        }
        main.doc-content th {
          background-color: var(--md-sys-color-surface-container);
          color: var(--md-sys-color-primary);
          font-weight: 600;
          font-family: var(--md-sys-font-heading);
        }
        main.doc-content tr:last-child td { border-bottom: none; }
        main.doc-content tr:hover td { background-color: var(--md-sys-color-surface-container-high); }
        pre.mermaid {
          background: none;
          border: none;
          padding: 1.5rem 0;
          display: flex;
          justify-content: center;
        }
        nav.changelog-toc {
          display: flex;
          flex-wrap: wrap;
          gap: 0.5rem;
          margin: 1.25rem 0 2rem;
        }
        a.changelog-pill { text-decoration: none; transition: opacity 0.15s ease; }
        a.changelog-pill:hover { opacity: 0.85; }
        details.changelog-release {
          padding-bottom: 1rem;
          margin-bottom: 1.25rem;
          border-bottom: 1px solid var(--md-sys-color-outline-variant);
          scroll-margin-top: 5.5rem;
        }
        details.changelog-release:last-of-type { border-bottom: none; margin-bottom: 0; }
        summary.changelog-summary {
          display: flex;
          align-items: center;
          justify-content: space-between;
          cursor: pointer;
          font-family: var(--md-sys-font-heading);
          font-size: 1.35rem;
          font-weight: 700;
          color: var(--md-sys-color-primary);
          padding: 0.4rem 0;
        }
        a.changelog-anchor {
          font-size: 1rem;
          text-decoration: none;
          opacity: 0.6;
          margin-left: 0.75rem;
        }
        a.changelog-anchor:hover { opacity: 1; }
        .navgraph-meta {
          display: flex;
          flex-wrap: wrap;
          align-items: center;
          gap: 0.75rem;
          margin: 1rem 0 1.5rem;
        }
        .navgraph-controls {
          position: sticky;
          top: 4.25rem;
          z-index: 20;
          display: flex;
          flex-wrap: wrap;
          align-items: center;
          gap: 0.85rem 1.25rem;
          padding: 0.85rem 1rem;
          margin: 1rem 0 1.5rem;
          background-color: var(--md-sys-color-surface-container-high);
          border: 1px solid var(--md-sys-color-outline-variant);
          border-radius: var(--md-sys-shape-corner-medium);
          box-shadow: 0 4px 14px rgba(0, 0, 0, 0.08);
        }
        .navgraph-control-group {
          display: inline-flex;
          align-items: center;
          gap: 0.45rem;
          font-size: 0.875rem;
          font-weight: 500;
          color: var(--md-sys-color-on-surface-variant);
        }
        .navgraph-control-group select,
        .navgraph-control-group input[type="number"] {
          font: inherit;
          color: var(--md-sys-color-on-surface);
          background-color: var(--md-sys-color-surface);
          border: 1px solid var(--md-sys-color-outline);
          border-radius: var(--md-sys-shape-corner-small);
          padding: 0.35rem 0.55rem;
        }
        .navgraph-control-group input[type="number"] {
          width: 5.25rem;
          font-variant-numeric: tabular-nums;
        }
        .navgraph-dim-inputs {
          display: inline-flex;
          align-items: center;
          gap: 0.4rem;
        }
        .navgraph-dim-sep {
          color: var(--md-sys-color-on-surface-variant);
          font-weight: 600;
        }
        .navgraph-grid {
          display: grid;
          grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
          gap: 1.5rem;
          margin-top: 1.5rem;
        }
        .navgraph-grid[data-mode="medium"] {
          grid-template-columns: repeat(auto-fill, minmax(380px, 1fr));
        }
        .navgraph-grid[data-mode="expanded"],
        .navgraph-grid[data-mode="desktop"],
        .navgraph-grid[data-mode="freeform"] {
          grid-template-columns: 1fr;
        }
        .navgraph-card {
          background-color: var(--md-sys-color-surface-container);
          border: 1px solid var(--md-sys-color-outline-variant);
          border-radius: var(--md-sys-shape-corner-medium);
          padding: 1rem;
          display: flex;
          flex-direction: column;
          gap: 0.75rem;
          overflow-x: auto;
        }
        .navgraph-card h3 { margin: 0; font-size: 1.05rem; word-break: break-word; }
        .navgraph-viewport-stage {
          display: flex;
          justify-content: center;
          align-items: flex-start;
          padding: 0.5rem;
          overflow: auto;
        }
        .navgraph-viewport-frame {
          position: relative;
          width: var(--vp-render-w, 260px);
          height: var(--vp-render-h, 577px);
          max-width: 100%;
          border-radius: var(--md-sys-shape-corner-small);
          border: 2px solid var(--md-sys-color-outline);
          background-color: var(--md-sys-color-surface-container-lowest);
          overflow: hidden;
          box-shadow: 0 4px 12px rgba(0, 0, 0, 0.12);
          transition: width 120ms ease, height 120ms ease;
        }
        .navgraph-grid.is-dragging .navgraph-viewport-frame {
          transition: none;
          user-select: none;
        }
        .navgraph-viewport-frame a.navgraph-thumb-link {
          display: block;
          width: 100%;
          height: 100%;
        }
        .navgraph-card img.navgraph-thumb-img {
          width: 100%;
          height: 100%;
          object-fit: contain;
          display: block;
          border: 0;
          border-radius: 0;
          background-color: var(--md-sys-color-surface-container-lowest);
        }
        .navgraph-resize-handle {
          display: none;
          position: absolute;
          z-index: 5;
          touch-action: none;
        }
        .navgraph-grid[data-mode="freeform"] .navgraph-resize-handle {
          display: block;
        }
        .navgraph-resize-x {
          top: 0;
          right: 0;
          width: 12px;
          height: calc(100% - 16px);
          cursor: ew-resize;
          background: linear-gradient(to left, rgba(103, 80, 164, 0.25), transparent);
        }
        .navgraph-resize-y {
          left: 0;
          bottom: 0;
          height: 12px;
          width: calc(100% - 16px);
          cursor: ns-resize;
          background: linear-gradient(to top, rgba(103, 80, 164, 0.25), transparent);
        }
        .navgraph-resize-xy {
          right: 0;
          bottom: 0;
          width: 18px;
          height: 18px;
          cursor: nwse-resize;
          background: var(--md-sys-color-primary);
          border-top-left-radius: 6px;
          opacity: 0.85;
        }
        footer.app-footer {
          text-align: center;
          padding: 2.5rem 1rem;
          background-color: var(--md-sys-color-surface-container-low);
          border-top: 1px solid var(--md-sys-color-outline-variant);
          font-size: 0.9rem;
          color: var(--md-sys-color-on-surface-variant);
        }
        footer.app-footer a { color: var(--md-sys-color-primary); text-decoration: none; }
      </style>
    </head>
    <body>
      <header class="app-bar">
        <a href="${basePrefix}index.html" class="brand">
          <span>AI Job Tracker</span>
          <span class="badge">${SiteMarkdownRenderer.escapeHtml(version)}</span>
        </a>
        <nav class="app-nav">
          <a href="${basePrefix}readme/index.html" class="${if (currentNav == "readme") "active" else ""}">Overview</a>
          <a href="${basePrefix}navgraph/index.html" class="${if (currentNav == "navgraph") "active" else ""}">Nav Graph</a>
          <a href="${basePrefix}dependencies/index.html" class="${if (currentNav == "dependencies") "active" else ""}">Dependencies</a>
          <a href="${basePrefix}dokka/index.html" class="${if (currentNav == "dokka") "active" else ""}">API Docs (Dokka)</a>
          <a href="${basePrefix}tasks/index.html" class="${if (currentNav == "tasks") "active" else ""}">Task Catalog</a>
          <a href="${basePrefix}changelog/index.html" class="${if (currentNav == "changelog") "active" else ""}">Changelog</a>
          <a href="$GITHUB_REPOSITORY_URL" target="_blank" rel="noopener">GitHub</a>
          <button class="theme-toggle" onclick="toggleTheme()">🌓 Theme</button>
        </nav>
      </header>

      <main class="doc-content">
        $bodyContent
      </main>

      <footer class="app-footer">
        <p>
          Designed and engineered by <a href="https://www.fnc314.dev" target="_blank" rel="noopener">Franco N. Colaizzi</a> ·
          <a href="$GITHUB_REPOSITORY_URL" target="_blank" rel="noopener">ai-job-tracker</a> ·
          Published on <a href="https://ai-job-tracker.fnc314.dev">ai-job-tracker.fnc314.dev</a>
        </p>
      </footer>

      <script>
        function toggleTheme() {
          const current = document.documentElement.getAttribute('data-theme');
          const next = current === 'dark' ? 'light' : 'dark';
          document.documentElement.setAttribute('data-theme', next);
          localStorage.setItem('theme', next);
        }
        const savedTheme = localStorage.getItem('theme');
        if (savedTheme) {
          document.documentElement.setAttribute('data-theme', savedTheme);
        }
      </script>
      <script type="module">
        import mermaid from 'https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs';
        const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
        mermaid.initialize({ startOnLoad: true, theme: isDark ? 'dark' : 'neutral' });
      </script>
    </body>
    </html>
    """.trimIndent()

  private companion object {
    private const val GITHUB_REPOSITORY_URL: String = "https://github.com/fnc314/ai-job-tracker"
  }
}
