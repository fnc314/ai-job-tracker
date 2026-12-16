package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.FirestoreException
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import java.io.IOException
import java.util.concurrent.ExecutionException

/**
 * CLI command that verifies connectivity and read access to the remote application store.
 */
internal class CheckCommand : CliktCommand(name = "check") {
  override fun run() {
    val t = Terminal()
    try {
      val db = RemoteDataSourceProvider.remote
      val count = db.collection("applications").limit(1).get().get().size()
      t.println(
        green("✓ Connection to Firestore verified successfully (applications accessible, count >= $count)"),
      )
    } catch (e: ExecutionException) {
      failCheck(t, e)
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      failCheck(t, e)
    } catch (e: FirestoreException) {
      failCheck(t, e)
    } catch (e: IOException) {
      failCheck(t, e)
    } catch (e: IllegalStateException) {
      failCheck(t, e)
    }
  }

  private fun failCheck(t: Terminal, error: Throwable): Nothing {
    t.println(red("✗ Firestore connection check failed: ${error.message}"))
    throw error
  }
}
