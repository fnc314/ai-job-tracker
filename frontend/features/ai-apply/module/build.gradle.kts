plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.dependencies.koin)
    alias(tools.plugins.projects.dependencies.navigation)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.features.aiApply.ui)
            implementation(projects.features.aiApply.domain)
            implementation(projects.features.aiApply.data)
            implementation(projects.core.data)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            // implementation(libs.koin.test)
        }
    }
}
