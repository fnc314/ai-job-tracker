plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
    alias(tools.plugins.projects.dependencies.di)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.designSystem)
            api(projects.core.data)
            implementation(projects.core.network)
            implementation(projects.core.logging)
            implementation(libs.bundles.coil)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {
    androidMainImplementation(libs.androidx.core.ktx)
}
