plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
    alias(tools.plugins.projects.dependencies.serialization)
    alias(tools.plugins.projects.dependencies.navigation)
}

kotlin {
  sourceSets {
    commonTest.dependencies {
      implementation(libs.kotlin.test)
    }
  }
}
