plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.dependencies.serialization)
  alias(tools.plugins.projects.dependencies.di)
  alias(tools.plugins.projects.dependencies.firebase)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.core.navigation)
      implementation(projects.core.auth)
      implementation(projects.core.data)
      implementation(projects.core.logging)
      implementation(projects.core.network)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.bundles.ktor.client)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
      implementation(libs.ktor.client.mock)
    }
    androidMain.dependencies {
      implementation(libs.firebase.remote.config)
      implementation(libs.kotlinx.coroutinesPlayServices)
    }
    jvmMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
    }
    iosMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
    }
    jsMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
    }
    wasmJsMain.dependencies {
      implementation(libs.kotlinx.coroutines.core)
    }
  }
}
