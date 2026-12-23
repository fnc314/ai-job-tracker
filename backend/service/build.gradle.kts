plugins {
  alias(tools.plugins.projects.backend.service)
  alias(libs.plugins.kotlinSerialization)
  application
}

application {
  mainClass.set("dev.fnc314.aijobtracker.backend.MainKt")
}

dependencies {
  implementation(projects.ai.client)
  implementation(projects.jobPost.ranking)
  implementation(projects.jobPost.scraping)
  implementation(projects.skills.runtime)
  implementation(projects.skills.search.core)
  implementation(projects.artifactCompilation)
  implementation(projects.companyMetadataEnrichment)
  implementation(projects.oauth)
  implementation(local.records.proto)
  implementation(local.records.parser)
  implementation(libs.protobuf.kotlin)

  testImplementation(kotlin("test"))
  testImplementation(libs.ktor.server.test.host)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.mockk)
}

