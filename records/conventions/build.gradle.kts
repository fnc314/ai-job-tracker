plugins {
  alias(tools.plugins.projects.kotlin.multiplatform)
  `maven-publish`
}

kotlin {
  sourceSets {
    commonTest.dependencies {
      implementation(kotlin("test"))
    }
  }
}

publishing {
  publications {
    withType<MavenPublication> {
      groupId = "dev.fnc314.aijobtracker.records"
      version = local.versions.version.get()
    }
  }
}
