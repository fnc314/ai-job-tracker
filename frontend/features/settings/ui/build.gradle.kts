plugins {
    alias(tools.plugins.projects.kotlin.multiplatform)
    alias(tools.plugins.projects.android.kmp.library)
    alias(tools.plugins.projects.compose)
    alias(tools.plugins.projects.dependencies.compose)
    alias(tools.plugins.projects.dependencies.navigation)
    alias(tools.plugins.projects.dependencies.serialization)
}

val generateBuildVersion = tasks.register("generateBuildVersion") {
    val versionValue = local.versions.version
    val outputDir = layout.buildDirectory.dir("generated/source/buildVersion/commonMain/kotlin")
    inputs.property("version", versionValue)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("dev/fnc314/aijobtracker/frontend/features/settings/ui/BuildVersion.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package dev.fnc314.aijobtracker.frontend.features.settings.ui

            /** Canonical repository semantic version (`X.Y.Z`). */
            internal const val REPO_VERSION: String = "${versionValue.get()}"
            """.trimIndent() + "\n",
        )
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuildVersion)
            dependencies {
                implementation(projects.core.navigation)
                implementation(projects.core.widgets)
                implementation(projects.features.settings.domain)
                implementation(projects.features.signIn.domain)
                implementation(libs.bundles.androidx.lifecycle.compose)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        commonTest.dependencies {
            implementation(projects.core.auth)
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {
    androidMainImplementation(libs.androidx.activity.compose)
}

