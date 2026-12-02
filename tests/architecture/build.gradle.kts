plugins {
  alias(libs.plugins.local.kotlin.jvm)
}

dependencies {
  testImplementation(project(":common"))
  testImplementation(libs.konsist)
  testImplementation(libs.kotlin.test)
}

tasks.test {
  useJUnitPlatform()
}
