plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.dependencies.serialization)
  alias(tools.plugins.projects.dependencies.di)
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