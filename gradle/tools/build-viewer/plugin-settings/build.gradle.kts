plugins {
  kotlin("jvm")
  `java-gradle-plugin`
}

group = rootProject.property("group").toString()
version = rootProject.property("version").toString()

kotlin {
  explicitApi()
  jvmToolchain(21)
}

dependencies {
  gradleApi()
  implementation(project(":model"))
  testImplementation(kotlin("test"))
}

gradlePlugin {
  plugins {
    create("build-viewer-settings") {
      id = "dev.fnc314.gradle.plugins.build-viewer.settings"
      displayName = "Build Viewer Settings Plugin"
      description = "Captures composite includeBuild topology and optionally auto-applies project build reporting."
      implementationClass = "dev.fnc314.gradle.plugins.buildviewer.settings.BuildViewerSettingsPlugin"
    }
  }
}

tasks.test {
  useJUnitPlatform()
}
