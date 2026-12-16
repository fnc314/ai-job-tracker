plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.compose)
  alias(tools.plugins.projects.dependencies.compose)
  alias(tools.plugins.projects.dependencies.koin)
  alias(tools.plugins.projects.dependencies.navigation)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.features.scrapeResult.ui)
      implementation(projects.core.navigation)
      implementation(projects.features.scrape.domain)
      implementation(projects.features.scrapeResult.domain)
      implementation(projects.features.scrapeResult.data)
      implementation(libs.koin.core)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
    }
  }
}