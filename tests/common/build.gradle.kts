plugins {
  alias(tools.plugins.projects.kotlin.jvm)
}

dependencies {
  api(libs.konsist)
  api(libs.kotlin.test)
}
