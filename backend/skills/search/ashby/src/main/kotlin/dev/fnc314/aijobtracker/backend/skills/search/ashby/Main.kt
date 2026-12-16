@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.ashby

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `ashby-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(AshbySearchSkill.descriptor, args)
}
