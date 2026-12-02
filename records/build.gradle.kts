plugins {
  alias(tools.plugins.docs.node)
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.protobuf) apply false
  alias(libs.plugins.dokka) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.kotlin.jvm) apply false
}

val recordsVersion = local.versions.version.get()

subprojects {
  group = "dev.fnc314.aijobtracker.records"
  version = recordsVersion

  apply(plugin = "maven-publish")

  afterEvaluate {
    configure<PublishingExtension> {
      publications {
        create<MavenPublication>("maven") {
          from(components["java"])
        }
      }
    }
  }
}

tasks.register("detekt") {
  group = "verification"
  description = "Runs Detekt across records leaf modules"
  dependsOn(
    subprojects
      .filter { it.childProjects.isEmpty() }
      .map { "${it.path}:detekt" },
  )
}
