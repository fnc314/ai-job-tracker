plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.dependencies.di)
  alias(tools.plugins.projects.dependencies.datasource)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.logging)
      implementation(projects.features.jobApplicationsList.domain)
      implementation(projects.core.data)
      implementation(libs.kotlinx.coroutines.core)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}
