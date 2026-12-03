plugins {
  alias(libs.plugins.local.kotlin.multiplatform)
  alias(libs.plugins.local.android.kmp.library)
  alias(libs.plugins.local.dependencies.di)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.features.scrapeResult.domain)
      implementation(projects.features.scrape.domain)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}