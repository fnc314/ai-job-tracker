@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.icims

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `icims-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(IcimsSearchSkill.descriptor, args)
}
