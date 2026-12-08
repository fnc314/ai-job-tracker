plugins {
  alias(tools.plugins.docs.node)
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.protobuf) apply false
  alias(libs.plugins.dokka) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.local.detekt.aggregate)
  alias(libs.plugins.local.kotlin.jvm) apply false
}

