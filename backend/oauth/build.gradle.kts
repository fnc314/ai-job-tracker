plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
}

dependencies {
    implementation(libs.firebase.admin)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
    testImplementation(libs.mockk)
}
