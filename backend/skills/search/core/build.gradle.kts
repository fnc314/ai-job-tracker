plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
}

base {
  archivesName.set("skills-search-core")
}

dependencies {
  api(projects.skills.runtime)
  implementation(local.records.proto)
  implementation(local.records.parser)
  implementation(libs.protobuf.kotlin)
  implementation(libs.clikt)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.ktor.client.core)
  implementation(libs.ktor.client.cio)

  testImplementation(kotlin("test"))
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.ktor.client.mock)
}
