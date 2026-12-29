plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  alias(tools.plugins.projects.android.kmp.library)
  alias(tools.plugins.projects.compose)
  alias(tools.plugins.projects.dependencies.compose)
  alias(tools.plugins.projects.dependencies.serialization)
  alias(tools.plugins.projects.dependencies.di)
  alias(tools.plugins.projects.dependencies.datasource)
  alias(tools.plugins.projects.dependencies.firebase)
  alias(libs.plugins.ksp)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.core.navigation)
      implementation(projects.core.auth)
      implementation(projects.core.logging)
      implementation(projects.core.network)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.datetime)
      implementation(libs.bundles.ktor.client)
    }
    commonTest.dependencies {
      implementation(libs.kotlin.test)
      implementation(libs.kotlinx.coroutines.test)
      implementation(libs.ktor.client.mock)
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
  add("kspAndroid", libs.androidx.room3.compiler)
  add("kspJvm", libs.androidx.room3.compiler)
  add("kspIosArm64", libs.androidx.room3.compiler)
  add("kspIosSimulatorArm64", libs.androidx.room3.compiler)
  add("kspJs", libs.androidx.room3.compiler)
  add("kspWasmJs", libs.androidx.room3.compiler)
}

dokka {
  dokkaSourceSets.matching { it.name.startsWith("ios") }.configureEach {
    suppress.set(true)
    classpath.setFrom(emptyList<Any>())
  }
}
