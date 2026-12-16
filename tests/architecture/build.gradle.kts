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
  // Konsist scans repository Kotlin sources directly from disk outside Gradle task inputs.
  // Never treat architectural/standards assessments as up-to-date or cacheable.
  outputs.upToDateWhen { false }
  outputs.cacheIf { false }
}
