plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.compose)
  alias(tools.plugins.projects.dependencies.compose)
  alias(tools.plugins.projects.dependencies.serialization)
  alias(tools.plugins.projects.dependencies.di)
  alias(tools.plugins.projects.dependencies.datasource)
  alias(tools.plugins.projects.dependencies.firebase)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.data)
      implementation(projects.core.logging)
      implementation(projects.core.network)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.datetime)
      implementation(libs.bundles.ktor.client)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
    }
    jvmMain.dependencies {
      implementation(libs.bundles.ktor.client.jvm)
    }
    iosMain.dependencies {
      implementation(libs.bundles.ktor.client.ios)
    }
    jsMain.dependencies {
      implementation(libs.bundles.ktor.client.js)
    }
  }
}

dependencies {
  androidMainImplementation(libs.bundles.ktor.client.android)
  androidMainImplementation(libs.kotlinx.coroutinesPlayServices)
}
