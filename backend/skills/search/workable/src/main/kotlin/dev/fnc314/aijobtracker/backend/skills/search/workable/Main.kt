@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.workable

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchCliApp

/**
 * CLI entrypoint for the `workable-search` Kotlin skill tool.
 *
 * @param args Command-line arguments (`search`, `health`).
 */
public fun main(args: Array<String>): Unit {
  PortalSearchCliApp.run(WorkableSearchSkill.descriptor, args)
}
