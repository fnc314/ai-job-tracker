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
            api(projects.features.aiApply.ui)
            implementation(projects.core.data)
            implementation(projects.core.documents)
            implementation(projects.core.navigation)
            implementation(projects.features.aiApply.domain)
            implementation(projects.features.aiApply.data)
            implementation(projects.features.documentsViewer.ui)
            implementation(projects.features.documentsViewer.domain)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            // implementation(libs.koin.test)
        }
    }
}
