plugins {
  alias(tools.plugins.docs.node)
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.dokka) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.kotlin.jvm) apply false
  alias(libs.plugins.local.backend.service) apply false
}

val backendVersion = local.versions.version.get()

subprojects {
  group = "dev.fnc314.aijobtracker.backend"
  version = backendVersion
}

// Forwarding tasks for composite builds and root task orchestration
tasks.register("run") {
  group = "application"
  description = "Runs the main backend service application"
  dependsOn(":service:run")
}

tasks.register("installDist") {
  group = "distribution"
  description = "Installs the backend service distribution"
  dependsOn(":service:installDist")
}

tasks.register("jar") {
  group = "build"
  description = "Assembles the backend service JAR"
  dependsOn(":service:jar")
}

tasks.register("detekt") {
  group = "verification"
  description = "Runs Detekt across backend leaf modules"
  dependsOn(
    subprojects
      .filter { it.childProjects.isEmpty() }
      .map { "${it.path}:detekt" },
  )
}

