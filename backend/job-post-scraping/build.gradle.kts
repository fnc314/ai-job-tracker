plugins {
  alias(libs.plugins.local.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  `maven-publish`
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)

    testImplementation(kotlin("test"))
}

java {
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            groupId = "dev.fnc314.aijobtracker.backend"
            artifactId = "job-post-scraping"
            version = local.versions.version.get()
        }
    }
}
