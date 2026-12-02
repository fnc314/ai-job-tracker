plugins {
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.dokka) apply false
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.kotlin.jvm) apply false
}

val internalVersion = local.versions.version.get()

subprojects {
  group = "dev.fnc314.aijobtracker.internal"
  version = internalVersion
}

tasks.register("detekt") {
  group = "verification"
  description = "Runs Detekt across internal leaf modules"
  dependsOn(
    subprojects
      .filter { it.childProjects.isEmpty() }
      .map { "${it.path}:detekt" },
  )
}
