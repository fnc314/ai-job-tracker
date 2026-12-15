plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  `maven-publish`
}

dependencies {
    implementation(libs.kotlinx.serialization.json)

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
            artifactId = "job-post-ranking"
            version = local.versions.version.get()
        }
    }
}
