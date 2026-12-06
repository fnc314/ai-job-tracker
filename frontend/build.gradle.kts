plugins {
  alias(tools.plugins.docs.node)
  alias(tools.plugins.docs.leaf) apply false
  alias(libs.plugins.detekt) apply false
  // this is necessary to avoid the plugins to be loaded multiple times
  // in each subproject's classloader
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
  alias(libs.plugins.local.compose) apply false
  alias(libs.plugins.local.dependencies.compose) apply false
  alias(libs.plugins.local.dependencies.serialization) apply false
  alias(libs.plugins.local.dependencies.di) apply false
  alias(libs.plugins.local.dependencies.koin) apply false
}


val frontendVersion = local.versions.version.get()
val docsLeafPluginId = tools.plugins.docs.leaf.get().pluginId

subprojects {
  val subprojectPath = path.removePrefix(":").replace(":", ".")
  group = "dev.fnc314.aijobtracker.$subprojectPath"
  version = frontendVersion

  apply(plugin = docsLeafPluginId)

  plugins.withId("application") {
    configurations.named("runtimeClasspath") {
      // Compose 1.13's empty JetBrains desktop bridge jars collide with AndroidX implementation jars.
      exclude(group = "org.jetbrains.compose.runtime", module = "runtime-desktop")
      exclude(group = "org.jetbrains.compose.runtime", module = "runtime-saveable-desktop")
    }
  }
}
