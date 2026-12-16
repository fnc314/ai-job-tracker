@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.greenhouse

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `greenhouse-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(GreenhouseSearchSkill.descriptor, args)
}
