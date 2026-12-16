@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.hnhiring

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `hn-hiring-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `detail`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(HnHiringSearchSkill.descriptor, args)
}
