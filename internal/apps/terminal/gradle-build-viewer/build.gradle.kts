plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  application
}

application {
  mainClass.set("dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.MainKt")
}

dependencies {
  implementation(libs.clikt)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.mordant)
  implementation(libs.mordant.jna)

  // Exclude FFM provider which requires JVM 22+ and fails at runtime on getStdinTermios()
  configurations.all {
    exclude(group = "com.github.ajalt.mordant", module = "mordant-jvm-ffm-jvm")
  }

  testImplementation(libs.kotlin.test)
}
