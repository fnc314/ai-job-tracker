plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
      implementation(projects.features.scrape.domain)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
    }
  }
}