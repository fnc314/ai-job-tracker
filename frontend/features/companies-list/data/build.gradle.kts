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
            implementation(projects.features.companiesList.domain)
            implementation(projects.core.data)
            implementation(local.records.conventions)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}
