plugins {
  alias(libs.plugins.kotlinMultiplatform)
  alias(libs.plugins.composeMultiplatform)
  alias(libs.plugins.composeCompiler)
  alias(tools.plugins.docs.leaf)
  alias(tools.plugins.projects.coordinates)
}

kotlin {
  explicitApi()

  js {
    outputModuleName = "aiJobTrackerExtensionCore"
    browser {
      commonWebpackConfig {
        outputFileName = "sidepanel.js"
      }
    }
    binaries.executable()
  }

  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.designSystem)
      implementation(projects.core.widgets)
      implementation(libs.compose.ui)
      implementation(libs.compose.material3)
    }
  }
}
