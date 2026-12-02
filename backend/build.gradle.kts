plugins {
  alias(tools.plugins.docs.node)
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinSerialization) apply false
  alias(libs.plugins.dokka) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.kotlin.jvm) apply false
  alias(libs.plugins.local.backend.service) apply false
  alias(tools.plugins.projects.skill.tool) apply false
}

val backendVersion = local.versions.version.get()

subprojects {
  group = when {
    path.startsWith(":skills:search:") -> "dev.fnc314.aijobtracker.backend.skills.search"
    path.startsWith(":skills:") -> "dev.fnc314.aijobtracker.backend.skills"
    else -> "dev.fnc314.aijobtracker.backend"
  }
  version = backendVersion
}

val assembleAllSkillJars = tasks.register("assembleAllSkillJars") {
  group = "build"
  description = "Assembles executable fat JARs for all skill tool subprojects."
}

subprojects {
  plugins.withId("dev.fnc314.aijobtracker.gradletools.projects.skill-tool") {
    val subproject = this@subprojects
    assembleAllSkillJars.configure {
      dependsOn(subproject.tasks.named("skillJar"))
    }
  }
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

