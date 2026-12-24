plugins {
  kotlin("jvm")
  kotlin("plugin.serialization")
}

group = rootProject.property("group").toString()
version = rootProject.property("version").toString()

kotlin {
  explicitApi()
  jvmToolchain(21)
}

dependencies {
  api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
  testImplementation(kotlin("test"))
}

tasks.test {
  useJUnitPlatform()
}
