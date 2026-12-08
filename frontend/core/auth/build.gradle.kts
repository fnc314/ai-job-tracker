plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.dependencies.serialization)
    alias(tools.plugins.projects.dependencies.di)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.firebase.auth)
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
