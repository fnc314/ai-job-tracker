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
    create("build-viewer-project") {
      id = "dev.fnc314.gradle.plugins.build-viewer.project"
      displayName = "Build Viewer Project Plugin"
      description = "Self-reports project Gradle properties, plugins, extensions, dependencies, and tasks as JSON."
      implementationClass = "dev.fnc314.gradle.plugins.buildviewer.project.ProjectBuildReportPlugin"
    }
    create("build-viewer-root") {
      id = "dev.fnc314.gradle.plugins.build-viewer.root"
      displayName = "Build Viewer Root Plugin"
      description = "Collects project build reports across included builds and serves them over loopback HTTP."
      implementationClass = "dev.fnc314.gradle.plugins.buildviewer.project.RootBuildReportPlugin"
    }
  }
}

tasks.test {
  useJUnitPlatform()
}
