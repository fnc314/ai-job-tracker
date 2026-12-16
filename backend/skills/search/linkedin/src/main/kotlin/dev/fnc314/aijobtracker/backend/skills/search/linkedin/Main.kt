@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.linkedin

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `linkedin-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(LinkedinSearchSkill.descriptor, args)
}
