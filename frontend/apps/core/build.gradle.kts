plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.compose)
  alias(tools.plugins.projects.dependencies.compose)
  alias(tools.plugins.projects.dependencies.serialization)
  alias(tools.plugins.projects.dependencies.di)
  alias(tools.plugins.projects.dependencies.navigation)
}

kotlin {
  js {
    binaries.executable()
  }
  @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
  wasmJs {
    binaries.executable()
  }
  listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "Shared"
      isStatic = true
      export(projects.core.remoteConfig)
    }
  }
  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.logging)
      implementation(projects.core.auth)
      implementation(projects.core.documents)
      implementation(projects.core.data)
      api(projects.core.remoteConfig)
      implementation(projects.core.network)
      implementation(projects.core.navigation)
      implementation(projects.core.designSystem)
      implementation(projects.core.widgets)

      // Feature Assembly Modules
      implementation(projects.features.signIn.module)
      implementation(projects.features.jobApplicationsList.module)
      implementation(projects.features.jobApplicationDetails.module)
      implementation(projects.features.companiesList.module)
      implementation(projects.features.companyDetails.module)
      implementation(projects.features.settings.module)
      implementation(projects.features.addJobApplication.module)
      implementation(projects.features.aiApply.module)
      implementation(projects.features.documentsViewer.module)
      implementation(projects.features.trackerEdits.module)
      implementation(projects.features.scrape.module)
      implementation(projects.features.scrapeResult.module)

      // Lifecycle
      implementation(libs.bundles.androidx.lifecycle.compose)

      // Expose koin-core for platform app entry points calling initApp()
      api(libs.koin.core)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
    }
    iosMain.dependencies {
      implementation(libs.kmp.inspector)
    }
    jsMain.dependencies {
      implementation(libs.wrappers.browser)
    }
    wasmJsMain.dependencies {
      implementation(libs.wrappers.browser)
    }
  }
}

dependencies {
  androidMainImplementation(libs.androidx.work.runtime.ktx)
  androidMainImplementation(libs.kmp.inspector)
  androidMainImplementation(libs.koin.androidx.workmanager)
}

val multiViewportNavGraphDir = layout.buildDirectory.dir("navgraph")

tasks.register<Test>("renderMultiViewportNavGraph") {
  group = "documentation"
  description = "Renders multi-viewport Light/Dark Compose screenshots and previews-manifest.json via Compose JVM"
  val jvmTestCompilation = kotlin.jvm().compilations.getByName("test")
  dependsOn("jvmTestClasses")
  testClassesDirs = jvmTestCompilation.output.classesDirs
  classpath = jvmTestCompilation.output.allOutputs + jvmTestCompilation.runtimeDependencyFiles
  outputs.dir(multiViewportNavGraphDir)
  systemProperty("navgraph.render.outputDir", multiViewportNavGraphDir.get().asFile.absolutePath)
  filter {
    includeTestsMatching("dev.fnc314.aijobtracker.frontend.app.core.previews.MultiViewportNavGraphScreenshotGeneratorTest")
  }
}
