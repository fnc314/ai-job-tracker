@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.freehire

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `freehire-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(FreeHireSearchSkill.descriptor, args)
}
