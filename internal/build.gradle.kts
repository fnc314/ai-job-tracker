plugins {
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.dokka) apply false
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.detekt.aggregate)
  alias(libs.plugins.local.kotlin.jvm) apply false
}

