plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
    alias(tools.plugins.projects.dependencies.koin)
    alias(tools.plugins.projects.dependencies.navigation)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.features.documentsViewer.ui)
            implementation(projects.features.documentsViewer.domain)
            implementation(projects.features.documentsViewer.data)
            implementation(projects.core.data)
            implementation(projects.core.documents)
            implementation(projects.core.navigation)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            // implementation(libs.koin.test)
        }
    }
}
