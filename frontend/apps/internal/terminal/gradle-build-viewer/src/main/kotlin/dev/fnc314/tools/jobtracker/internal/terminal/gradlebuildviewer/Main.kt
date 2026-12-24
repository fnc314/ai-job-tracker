package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer

import com.github.ajalt.clikt.core.main

/**
 * Main entrypoint launching [GradleBuildViewerCommand].
 *
 * @param args CLI arguments passed from the launcher script.
 */
public fun main(args: Array<String>) {
  GradleBuildViewerCommand().main(args)
}
