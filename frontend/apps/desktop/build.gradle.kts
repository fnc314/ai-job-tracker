import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(tools.plugins.projects.dependencies.compose)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.composeCompiler)
}

sourceSets {
  main {
    resources.srcDir("src/jvmMain/resources")
  }
}

dependencies {
  implementation(projects.apps.core)
  implementation(projects.core.data)
  implementation(projects.features.settings.ui)

  implementation(libs.compose.desktop)
  implementation(libs.kotlinx.coroutinesSwing)

  implementation(libs.compose.uiToolingPreview)
  runtimeOnly(libs.slf4j.simple)
}

compose.desktop {
  application {
    mainClass = "dev.fnc314.aijobtracker.frontend.apps.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
      packageName = "dev.fnc314.aijobtracker.frontend.apps.desktop"
      packageVersion = local.versions.version.get()

      macOS {
        bundleID = "dev.fnc314.aijobtracker.frontend.apps.desktop"
        iconFile.set(project.file("src/jvmMain/resources/icons/icon.icns"))
      }
      windows {
        iconFile.set(project.file("src/jvmMain/resources/icons/icon.ico"))
      }
      linux {
        iconFile.set(project.file("src/jvmMain/resources/icons/icon.png"))
      }
    }
  }
}