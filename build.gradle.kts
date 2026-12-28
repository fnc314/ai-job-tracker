import dev.fnc314.aijobtracker.gradletools.docs.branding.GenerateBrandIconsTask

plugins {
  alias(tools.plugins.docs.root)
  alias(tools.plugins.projects.build.report.root)
}

// Root build file for ai-job-tracker composite monorepo

dependencies {
  // Records Subsystem
  dokka(local.bundles.records)
  buildReport(local.bundles.records)

  // Tools & Project Plugins
  dokka(local.bundles.tools)

  // Backend Subsystem
  dokka(local.bundles.backend)
  buildReport(local.bundles.backend)

  // Frontend Subsystem
  dokka(local.bundles.frontend)
  buildReport(local.bundles.frontend)

  // Tests Subsystem
  buildReport(local.bundles.tests)
}

tasks.register("buildAll") {
  group = "build"
  description = "Assembles all included builds across records, backend, and frontend"
  dependsOn(
    gradle.includedBuild("records").task(":proto:jar"),
    gradle.includedBuild("records").task(":parser:jar"),
    gradle.includedBuild("backend").task(":jar"),
    gradle.includedBuild("frontend").task(":apps:cli:installDist"),
    gradle.includedBuild("frontend").task(":apps:terminal:installDist"),
  )
}

tasks.register<Sync>("exportNavGraphAssets") {
  group = "documentation"
  description = "Generates navigation graph JSON and multi-viewport Light/Dark Compose preview thumbnails into build/docs/navgraph"
  dependsOn(
    gradle.includedBuild("frontend").task(":apps:android:generateNavGraph"),
    gradle.includedBuild("frontend").task(":apps:core:renderMultiViewportNavGraph"),
  )
  from(layout.projectDirectory.dir("frontend/apps/android/build/navgraph"))
  from(layout.projectDirectory.dir("frontend/apps/core/build/navgraph"))
  into(layout.buildDirectory.dir("docs/navgraph"))
}

val kmpIncludedBuilds =
  listOf(
    gradle.includedBuild("frontend"),
    gradle.includedBuild("records"),
  )
val useYarnForKmpBuilds: Provider<Boolean> =
  providers
    .gradleProperty("kotlin.js.yarn")
    .map(String::toBoolean)
    .orElse(true)

val packageLockToYarnLockTasks: Map<String, String> =
  mapOf(
    "kotlinUpgradePackageLock" to "kotlinUpgradeYarnLock",
    "kotlinWasmUpgradePackageLock" to "kotlinWasmUpgradeYarnLock",
    "kotlinRestorePackageLock" to "kotlinRestoreYarnLock",
    "kotlinWasmRestorePackageLock" to "kotlinWasmRestoreYarnLock",
    "kotlinStorePackageLock" to "kotlinStoreYarnLock",
    "kotlinWasmStorePackageLock" to "kotlinWasmStoreYarnLock",
  )

packageLockToYarnLockTasks.values.forEach { lockTaskName ->
  tasks.register(lockTaskName) {
    group = "kotlin node"
    description = "Delegates $lockTaskName to KMP included builds"
    dependsOn(kmpIncludedBuilds.map { it.task(":$lockTaskName") })
  }
}

tasks.register<GenerateBrandIconsTask>("generateBrandIcons") {
  group = "branding"
  description = "Generates all platform app icon SVGs, PNGs, .ico, and .icns from brand_icon_master.svg and Style Dictionary tokens"
  masterSvg.set(layout.projectDirectory.file("assets/branding/brand_icon_master.svg"))
  tokensJson.set(layout.projectDirectory.file("design-tokens/build/brand-icons.json"))
  repoRootDir.set(layout.projectDirectory)
  webIconsDir.set(layout.projectDirectory.dir("frontend/apps/web/src/webMain/resources/icons"))
}

packageLockToYarnLockTasks.forEach { (packageLockTaskName, yarnLockTaskName) ->
  tasks.register(packageLockTaskName) {
    val targetTaskName =
      if (useYarnForKmpBuilds.get()) {
        yarnLockTaskName
      } else {
        packageLockTaskName
      }
    group = "kotlin node"
    description = "Delegates $packageLockTaskName to :$targetTaskName in KMP included builds"
    dependsOn(kmpIncludedBuilds.map { it.task(":$targetTaskName") })
  }
}