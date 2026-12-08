plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.dependencies.di)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kermit)
            implementation(libs.koin.core)
        }
        iosMain.dependencies {
            implementation(libs.kmp.inspector)
        }
    }
}

dependencies {
    androidMainImplementation(libs.kmp.inspector)
}
