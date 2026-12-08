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
            implementation(projects.core.documents)
            implementation(projects.core.data)
            implementation(projects.core.network)
            implementation(projects.features.jobApplicationDetails.domain)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.ktor.client.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.core)
        }
    }
}
