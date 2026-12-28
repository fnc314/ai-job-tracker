plugins {
  alias(tools.plugins.projects.android.application)
  alias(tools.plugins.projects.dependencies.firebase)
  alias(libs.plugins.composeCompiler)
  alias(libs.plugins.google.play.services)
  alias(libs.plugins.kotlinSerialization)
  id("com.google.devtools.ksp")
  alias(libs.plugins.navgraph)
}

ksp {
  arg("navgraph.annotatedOnly", "true")
}

navgraph {
  renderBackend.set(com.github.skydoves.navgraph.gradle.RenderBackend.ROBOLECTRIC)
}

val robolectricDeps: Configuration =
  configurations.create("robolectricDeps") {
    isCanBeConsumed = false
    isCanBeResolved = true
  }

dependencies {
  robolectricDeps("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
  implementation(projects.apps.core)
  implementation(projects.core.data)
  implementation(projects.core.designSystem)
  implementation(projects.core.navigation)
  implementation(projects.core.widgets)
  implementation(projects.features.scrape.ui)
  implementation(projects.features.scrapeResult.ui)
  implementation(libs.navigation3.runtime)
  implementation(libs.navigation3.ui)
  implementation(libs.compose.material3)

  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.firebase.messaging)
  implementation(libs.koin.android)
  implementation(libs.koin.androidx.workmanager)
  implementation(libs.koin.compose)
  implementation(libs.koin.core)

  implementation(libs.bundles.compose.tooling)
  debugImplementation(libs.compose.uiTooling)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.kotlin.test)
  testImplementation(libs.kotlinx.coroutines.test)
}

android {
  namespace = "dev.fnc314.aijobtracker.frontend.apps.android"
  compileSdk {
    version = release(libs.versions.android.compile.sdk.asProvider().get().toInt()) {
      minorApiLevel = libs.versions.android.compile.sdk.minor.get().toInt()
    }
  }

  defaultConfig {
    applicationId = "dev.fnc314.aijobtracker.frontend.apps.android"
    minSdk = libs.versions.android.min.sdk.get().toInt()
    targetSdk = libs.versions.android.target.sdk.get().toInt()
    versionCode = 20702
    versionName = local.versions.version.get()
  }
  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    jniLibs {
      keepDebugSymbols += listOf(
        "**/libandroidx.graphics.path.so",
        "**/libdatastore_shared_counter.so",
        "**/libsqliteJni.so",
      )
    }
  }
  signingConfigs {
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    debug {
      signingConfig = signingConfigs.getByName("debug")
    }
    release {
      isMinifyEnabled = false
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
    }
  }
  buildFeatures {
    compose = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
    }
  }
}

androidComponents {
  beforeVariants(selector().withBuildType("release")) { variant ->
    (variant as com.android.build.api.variant.HasUnitTestBuilder).enableUnitTest = true
  }
}

val robolectricDepsDir = layout.buildDirectory.dir("robolectric-deps")
val syncRobolectricDeps =
  tasks.register<Sync>("syncRobolectricDeps") {
    from(robolectricDeps)
    into(robolectricDepsDir)
  }

// Robolectric's ASM bytecode instrumentor does not support JDK 27 runtime classfiles (major 71).
// Run Android unit tests (including navgraph preview rendering) on the configured JVM target (JDK 21),
// and resolve Robolectric's android-all-instrumented jar through Gradle rather than MavenArtifactFetcher.
tasks.withType<Test>().configureEach {
  dependsOn(syncRobolectricDeps)
  systemProperty("robolectric.offline", "true")
  systemProperty("robolectric.dependency.dir", robolectricDepsDir.get().asFile.absolutePath)
  javaLauncher.set(
    javaToolchains.launcherFor {
      languageVersion.set(
        JavaLanguageVersion.of(
          libs.versions.jvm.target
            .get()
            .toInt(),
        ),
      )
    },
  )
}
