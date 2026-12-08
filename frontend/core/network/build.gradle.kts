plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.dependencies.serialization)
    alias(tools.plugins.projects.dependencies.di)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.auth)
            implementation(libs.bundles.ktor.client)
        }
        iosMain.dependencies {
            implementation(libs.bundles.ktor.client.ios)
            implementation(libs.kmp.inspector)
            implementation(libs.kmp.inspector.ktor)
        }
        jvmMain.dependencies {
            implementation(libs.bundles.ktor.client.jvm)
        }
        jsMain.dependencies {
            implementation(libs.bundles.ktor.client.js)
        }
    }
}

dependencies {
    androidMainImplementation(libs.bundles.ktor.client.android)
    androidMainImplementation(libs.kmp.inspector)
    androidMainImplementation(libs.kmp.inspector.ktor)
}
