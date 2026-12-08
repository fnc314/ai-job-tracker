package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Registers an aggregate `detekt` task on a subsystem root [Project] that depends on the `detekt`
 * task of every subproject applying [DetektConventionPlugin].
 */
public class DetektAggregateConventionPlugin : Plugin<Project>, BaseConventionPlugin {
  override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin(): Unit {
    val detektTask = tasks.register("detekt") { task ->
      task.group = "detekt"
      task.description = "Runs Detekt across ${project.name} modules"
    }

    subprojects.forEach { sub ->
      sub.plugins.withType(DetektConventionPlugin::class.java) {
        detektTask.configure { task ->
          task.dependsOn(sub.tasks.named("detekt"))
        }
      }
    }
  }
}
