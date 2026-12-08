plugins {
  alias(tools.plugins.projects.kotlin.jvm)
}

dependencies {
  testImplementation(project(":common"))
  testImplementation(libs.konsist)
  testImplementation(libs.kotlin.test)
}

tasks.test {
  useJUnitPlatform()
}
