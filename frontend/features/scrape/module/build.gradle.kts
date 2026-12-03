plugins {
  alias(libs.plugins.local.kotlin.multiplatform)
  alias(libs.plugins.local.android.kmp.library)
  alias(libs.plugins.local.dependencies.koin)
  alias(libs.plugins.local.dependencies.navigation)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.features.scrape.ui)
      implementation(projects.features.scrape.domain)
      implementation(projects.features.scrape.data)
      implementation(libs.koin.core)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
    }
  }
}