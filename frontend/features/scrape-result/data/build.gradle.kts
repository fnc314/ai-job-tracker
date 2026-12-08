plugins {
  alias(libs.plugins.local.kotlin.multiplatform)
  alias(libs.plugins.local.android.kmp.library)
  alias(libs.plugins.local.dependencies.serialization)
  alias(libs.plugins.local.dependencies.di)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
            implementation(projects.core.logging)
      implementation(projects.core.network)
      implementation(projects.features.scrapeResult.domain)
      implementation(projects.features.scrape.domain)
      implementation(libs.bundles.ktor.client)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
      implementation(libs.ktor.client.mock)
    }
  }
}