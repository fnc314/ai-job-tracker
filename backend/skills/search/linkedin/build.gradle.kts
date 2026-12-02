import dev.fnc314.aijobtracker.gradle.plugins.functional.SkillToolId

plugins {
  alias(tools.plugins.projects.skill.tool)
}

skillTool {
  id.set(SkillToolId.Search.LINKEDIN)
}

application {
  mainClass.set("dev.fnc314.aijobtracker.backend.skills.search.linkedin.MainKt")
}

dependencies {
  implementation(projects.skills.search.core)
  implementation(libs.ktor.client.core)
  implementation(libs.ktor.client.cio)

  testImplementation(kotlin("test"))
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.ktor.client.mock)
}
