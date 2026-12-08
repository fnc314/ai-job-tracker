plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.bundles.compose.ui)
            api(libs.materialKolor.core)
            api(libs.compose.icons.font.awesome.brands)
        }
    }
}

dependencies {
    androidMainImplementation(libs.androidx.core.ktx)
}
