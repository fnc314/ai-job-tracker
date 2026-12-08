plugins {
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.dokka) apply false
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.detekt) apply false
  alias(tools.plugins.projects.detekt.aggregate)
  alias(tools.plugins.projects.kotlin.jvm) apply false
}

