plugins {
  alias(libs.plugins.local.backend.service)
  alias(libs.plugins.kotlinSerialization)
  application
}

application {
  mainClass.set("dev.fnc314.aijobtracker.backend.MainKt")
}

dependencies {
  implementation(projects.ai.client)
  implementation(projects.jobPostRanking)
  implementation(projects.jobPostScraping)
  implementation(projects.artifactCompilation)
  implementation(projects.oauth)
  implementation(local.records.proto)
  implementation(local.records.parser)

  testImplementation(kotlin("test"))
  testImplementation(libs.ktor.server.test.host)
  testImplementation(libs.mockk)
}

