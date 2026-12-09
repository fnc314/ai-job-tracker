import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(tools.plugins.projects.dependencies.compose)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.composeCompiler)
}

dependencies {
  implementation(projects.apps.core)
  implementation(projects.core.data)

  implementation(libs.compose.desktop)
  implementation(libs.kotlinx.coroutinesSwing)

  implementation(libs.compose.uiToolingPreview)
  runtimeOnly(libs.slf4j.simple)
}

compose.desktop {
  application {
    mainClass = "dev.fnc314.aijobtracker.frontend.app.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "dev.fnc314.aijobtracker"
      packageVersion = local.versions.version.get()
    }
  }
}