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
            implementation(projects.core.documents)
            implementation(projects.core.logging)
            implementation(projects.core.navigation)
            implementation(projects.core.widgets)
            implementation(projects.features.documentsViewer.domain)
            implementation(libs.bundles.androidx.lifecycle.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.markdown.renderer.m3)
        }
    }
}
