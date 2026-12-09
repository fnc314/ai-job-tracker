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
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.google.play.services) apply false
  alias(tools.plugins.projects.multiplatform.library) apply false
  alias(tools.plugins.projects.kotlin.jvm) apply false
  alias(tools.plugins.projects.kotlin.multiplatform) apply false
  alias(tools.plugins.projects.android.application) apply false
  alias(tools.plugins.projects.android.kmp.library) apply false
  alias(tools.plugins.projects.detekt) apply false
  alias(tools.plugins.projects.detekt.aggregate)
  alias(tools.plugins.projects.compose) apply false
  alias(tools.plugins.projects.dependencies.compose) apply false
  alias(tools.plugins.projects.dependencies.serialization) apply false
  alias(tools.plugins.projects.dependencies.di) apply false
  alias(tools.plugins.projects.dependencies.koin) apply false
}