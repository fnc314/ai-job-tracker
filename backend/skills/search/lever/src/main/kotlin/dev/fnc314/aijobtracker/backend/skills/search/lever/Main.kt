@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.lever

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `lever-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(LeverSearchSkill.descriptor, args)
}
