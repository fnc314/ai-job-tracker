plugins {
  alias(libs.plugins.local.kotlin.multiplatform)
  alias(libs.plugins.local.android.kmp.library)
  alias(libs.plugins.local.compose)
  alias(libs.plugins.local.dependencies.compose)
  alias(libs.plugins.local.dependencies.serialization)
  alias(libs.plugins.local.dependencies.di)
  alias(libs.plugins.local.dependencies.datasource)
  alias(libs.plugins.local.dependencies.firebase)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.core.auth)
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
      implementation(libs.pdfbox)
      implementation(libs.bundles.ktor.client.jvm)
      implementation(local.records.proto)
      implementation(local.records.parser)
    }
    iosMain.dependencies {
      implementation(libs.bundles.ktor.client.ios)
      implementation(libs.kmp.inspector)
      implementation(libs.kmp.inspector.room3)
    }
    jsMain.dependencies {
      implementation(libs.bundles.ktor.client.js)
      implementation(libs.wrappers.browser)
    }
    wasmJsMain.dependencies {
      implementation(libs.wrappers.browser)
    }
  }
}

dependencies {
  androidMainImplementation(libs.bundles.ktor.client.android)
  androidMainImplementation(libs.kotlinx.coroutinesPlayServices)
  androidMainImplementation(libs.firebase.messaging)
  androidMainImplementation(libs.androidx.datastore.preferences)
  androidMainImplementation(libs.androidx.security.crypto)
  androidMainImplementation(libs.encrypted.datastore.preferences)
  androidMainImplementation(libs.kmp.inspector)
  androidMainImplementation(libs.kmp.inspector.room3)
}
