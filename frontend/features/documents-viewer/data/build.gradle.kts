plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.logging)
      implementation(projects.features.documentsViewer.domain)
      implementation(projects.core.documents)
      implementation(projects.core.data)
      implementation(projects.core.network)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.ktor.client.core)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}
