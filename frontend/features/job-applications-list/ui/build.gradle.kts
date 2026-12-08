plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
    alias(tools.plugins.projects.dependencies.di)
    alias(tools.plugins.projects.dependencies.navigation)
    alias(tools.plugins.projects.dependencies.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.navigation)
            implementation(projects.features.jobApplicationsList.domain)
            implementation(projects.core.widgets)
            implementation(projects.features.addJobApplication.ui)
            implementation(libs.bundles.androidx.lifecycle.compose)
            implementation(libs.bundles.coil)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
