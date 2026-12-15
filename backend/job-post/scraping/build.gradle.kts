plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  `maven-publish`
}

dependencies {
  api(projects.skills.runtime)
  api(projects.skills.search.core)
  implementation(projects.skills.search.ashby)
  implementation(projects.skills.search.freehire)
  implementation(projects.skills.search.greenhouse)
  implementation(projects.skills.search.hnHiring)
  implementation(projects.skills.search.icims)
  implementation(projects.skills.search.lever)
  implementation(projects.skills.search.linkedin)
  implementation(projects.skills.search.remoteok)
  implementation(projects.skills.search.smartrecruiters)
  implementation(projects.skills.search.taleo)
  implementation(projects.skills.search.workable)
  implementation(projects.skills.search.workday)
  implementation(projects.jobPost.ranking)
  implementation(local.records.proto)
  implementation(local.records.parser)
  implementation(libs.protobuf.kotlin)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.ktor.client.core)
  implementation(libs.ktor.client.cio)

  testImplementation(kotlin("test"))
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.ktor.client.mock)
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
