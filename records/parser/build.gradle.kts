plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  `maven-publish`
}

dependencies {
  implementation(projects.proto)
  implementation(libs.protobuf.kotlin)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(kotlin("test"))
}

publishing {
  publications {
    create<MavenPublication>("maven") {
      from(components["java"])
    }
  }
}

