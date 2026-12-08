plugins {
  alias(tools.plugins.docs.node)
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.androidApplication) apply false
  alias(libs.plugins.androidMultiplatformLibrary) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  alias(libs.plugins.composeCompiler) apply false
  alias(libs.plugins.kotlinJvm) apply false
  alias(libs.plugins.kotlinMultiplatform) apply false
  alias(libs.plugins.kotlinSerialization) apply false
  alias(libs.plugins.koin.compiler) apply false
  alias(libs.plugins.google.play.services) apply false
  alias(libs.plugins.local.multiplatform.library) apply false
  alias(libs.plugins.local.kotlin.jvm) apply false
  alias(libs.plugins.local.kotlin.multiplatform) apply false
  alias(libs.plugins.local.android.application) apply false
  alias(libs.plugins.local.android.kmp.library) apply false
  alias(libs.plugins.local.detekt) apply false
  alias(libs.plugins.local.detekt.aggregate)
  alias(libs.plugins.local.compose) apply false
  alias(libs.plugins.local.dependencies.compose) apply false
  alias(libs.plugins.local.dependencies.serialization) apply false
  alias(libs.plugins.local.dependencies.di) apply false
  alias(libs.plugins.local.dependencies.koin) apply false
}