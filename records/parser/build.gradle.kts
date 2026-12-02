plugins {
  alias(libs.plugins.local.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
}

dependencies {
  implementation(projects.proto)
  implementation(libs.protobuf.kotlin)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(kotlin("test"))
}

