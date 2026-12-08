plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.dependencies.serialization)
    alias(tools.plugins.projects.dependencies.di)
    alias(tools.plugins.projects.dependencies.datasource)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.logging)
            implementation(projects.features.signIn.domain)
            implementation(projects.core.auth)
            implementation(projects.core.data)
            implementation(projects.core.network)
            implementation(libs.kotlinx.coroutines.core)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.cio)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

dependencies {
    androidMainImplementation(libs.firebase.auth)
    androidMainImplementation(libs.androidx.credentials)
    androidMainImplementation(libs.androidx.credentials.play.services.auth)
    androidMainImplementation(libs.google.id)
    androidMainImplementation(libs.androidx.activity.compose)
}
