package dev.fnc314.aijobtracker.internal.terminal.roadmap

import com.github.ajalt.mordant.input.KeyboardEvent
import com.github.ajalt.mordant.input.RawModeScope
import com.github.ajalt.mordant.input.enterRawMode
import com.github.ajalt.mordant.input.isCtrlC
import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.terminal.Terminal
import java.io.IOException
import java.util.Scanner
import java.util.concurrent.TimeUnit

/** Raw terminal input, escape sequence decoding, and terminal dimension utilities for the roadmap TUI. */
internal object RoadmapTerminalInput {
  private const val STTY_TIMEOUT_SECONDS = 2L
  private const val DEFAULT_TERMINAL_WIDTH = 80
  private const val DEFAULT_TERMINAL_HEIGHT = 24
  private const val RAW_READ_MAX_ATTEMPTS = 50
  private const val RAW_READ_POLL_DELAY_MS = 20L

  private const val ASCII_ESC = 27
  private const val ASCII_LBRACKET = 91
  private const val ASCII_UP = 65
  private const val ASCII_DOWN = 66
  private const val ASCII_RIGHT = 67
  private const val ASCII_LEFT = 68
  private const val ASCII_ONE = 49
  private const val ASCII_THREE = 51
  private const val ASCII_TILDE = 126
  private const val ASCII_SEMICOLON = 59
  private const val MOD_SHIFT = 50
  private const val MOD_OPT = 51
  private const val MOD_CTRL = 52
  private const val MOD_SHIFT_OPT = 53
  private const val ASCII_SHIFT_TAB = 90
  private const val ASCII_CR = 13
  private const val ASCII_LF = 10
  private const val ASCII_TAB = 9
  private const val ASCII_DEL = 127
  private const val ASCII_BS = 8
  private const val ASCII_CTRL_D = 4
  private const val ASCII_CTRL_C = 3

  private val ARROW_NAMES = mapOf(
    ASCII_UP to "up",
    ASCII_DOWN to "down",
    ASCII_RIGHT to "right",
    ASCII_LEFT to "left",
  )

  private val MODIFIER_PREFIXES = mapOf(
    MOD_SHIFT to "shift_",
    MOD_OPT to "opt_",
    MOD_CTRL to "ctrl_",
    MOD_SHIFT_OPT to "shift_opt_",
  )

  /** Active terminal raw-input session supporting Mordant raw mode or `stty` fallback restoration. */
  internal class RawSession(
    /** Native Mordant raw mode scope, or `null` when using fallback or line-based input. */
    internal val rawMode: RawModeScope?,
    /** Whether `stty`-based raw byte reading is active instead of Mordant raw mode. */
    internal val useFallbackRawMode: Boolean,
    private val fallbackSttyRestore: ProcessBuilder?,
  ) {
    /** Closes raw mode and restores original terminal settings if fallback `stty` was enabled. */
    internal fun restore() {
      rawMode?.close()
      if (useFallbackRawMode) {
        try {
          fallbackSttyRestore?.start()?.waitFor(STTY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (e: IOException) {
          System.err.println("Warning: could not restore stty state: ${e.message}")
        } catch (e: InterruptedException) {
          Thread.currentThread().interrupt()
          System.err.println("Warning: interrupted restoring stty state: ${e.message}")
        }
      }
    }
  }

  /** Enters raw terminal mode on [t], falling back to `stty` or line input if unavailable. */
  internal fun enterRawSession(t: Terminal): RawSession = try {
    RawSession(rawMode = t.enterRawMode(), useFallbackRawMode = false, fallbackSttyRestore = null)
  } catch (e: IOException) {
    enterSttyFallbackSession(e.message)
  } catch (e: UnsupportedOperationException) {
    enterSttyFallbackSession(e.message)
  } catch (e: IllegalStateException) {
    enterSttyFallbackSession(e.message)
  }

  private fun enterSttyFallbackSession(nativeFailureReason: String?): RawSession = try {
    val sttyProcess = ProcessBuilder(
      "stty", "-f", "/dev/tty", "-echo", "-icanon", "-isig", "min", "1", "time", "0",
    )
      .redirectInput(ProcessBuilder.Redirect.INHERIT)
      .redirectOutput(ProcessBuilder.Redirect.DISCARD)
      .redirectError(ProcessBuilder.Redirect.DISCARD)
      .start()
    val completed = sttyProcess.waitFor(STTY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    if (completed && sttyProcess.exitValue() == 0) {
      val restoreCmd = ProcessBuilder("stty", "-f", "/dev/tty", "echo", "icanon", "isig")
        .redirectInput(ProcessBuilder.Redirect.INHERIT)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
      RawSession(rawMode = null, useFallbackRawMode = true, fallbackSttyRestore = restoreCmd)
    } else {
      System.err.println(
        yellow(
          "⚠ Raw terminal mode unavailable (${nativeFailureReason ?: "unsupported"}). Using line-based input.",
        ),
      )
      RawSession(rawMode = null, useFallbackRawMode = false, fallbackSttyRestore = null)
    }
  } catch (e: IOException) {
    System.err.println(
      yellow(
        "⚠ Raw terminal mode unavailable (${e.message ?: nativeFailureReason ?: "unsupported"}). Using line-based input.",
      ),
    )
    RawSession(rawMode = null, useFallbackRawMode = false, fallbackSttyRestore = null)
  } catch (e: InterruptedException) {
    Thread.currentThread().interrupt()
    System.err.println(
      yellow(
        "⚠ Raw terminal mode unavailable (${e.message ?: nativeFailureReason ?: "unsupported"}). Using line-based input.",
      ),
    )
    RawSession(rawMode = null, useFallbackRawMode = false, fallbackSttyRestore = null)
  }

  /** Reads and normalizes a single keypress or escape sequence from [session]. */
  internal fun readKey(session: RawSession): String {
    if (session.useFallbackRawMode) {
      return readKeyFallback()
    }
    val rm = session.rawMode ?: return readKeyFromScanner()
    return readKeyFromRawMode(rm)
  }

  private fun readKeyFromRawMode(rm: RawModeScope): String {
    var event: KeyboardEvent = rm.readKey()
    while (!event.isCtrlC && event.key.isEmpty()) {
      event = rm.readKey()
    }
    if (event.isCtrlC) {
      return "ctrl_c"
    }

    val key = event.key
    return when {
      key == "ArrowUp" -> applyModifiers("up", event)
      key == "ArrowDown" -> applyModifiers("down", event)
      key == "ArrowRight" -> applyModifiers("right", event)
      key == "ArrowLeft" -> applyModifiers("left", event)
      key == "Enter" -> "enter"
      key == "Tab" -> "tab"
      key == "Backspace" -> "backspace"
      key == "Delete" -> "delete"
      key == "Escape" -> "escape"
      key == "d" && event.ctrl -> "ctrl_d"
      else -> key
    }
  }

  private fun applyModifiers(direction: String, event: KeyboardEvent): String = when {
    event.shift -> "shift_$direction"
    event.alt -> "opt_$direction"
    else -> direction
  }

  private fun readKeyFallback(): String {
    val c1 = readRawByte() ?: return "enter"
    if (c1 == ASCII_ESC) {
      return readEscapeSequence()
    }
    return when (c1) {
      ASCII_CR, ASCII_LF -> "enter"
      ASCII_TAB -> "tab"
      ASCII_DEL, ASCII_BS -> "backspace"
      ASCII_CTRL_D -> "ctrl_d"
      ASCII_CTRL_C -> "ctrl_c"
      else -> String(charArrayOf(c1.toChar()))
    }
  }

  private fun readEscapeSequence(): String {
    val c2 = readRawByte() ?: return "escape"
    if (c2 != ASCII_LBRACKET) {
      return "escape"
    }
    val c3 = readRawByte() ?: return "escape"
    return ARROW_NAMES[c3] ?: when (c3) {
      ASCII_ONE -> readExtendedOneSequence(c3)
      ASCII_THREE -> readDeleteAlternateSequence(c3)
      ASCII_SHIFT_TAB -> "tab"
      else -> String(charArrayOf(ASCII_ESC.toChar(), c2.toChar(), c3.toChar()))
    }
  }

  private fun readExtendedOneSequence(c3: Int): String {
    val c4 = readRawByte() ?: return "escape"
    return when (c4) {
      ASCII_TILDE -> "delete"
      ASCII_SEMICOLON -> readModifiedArrowSequence()
      else -> String(charArrayOf(c3.toChar(), c4.toChar()))
    }
  }

  private fun readModifiedArrowSequence(): String {
    val c5 = readRawByte() ?: return "escape"
    val c6 = readRawByte() ?: return "escape"
    val modifier = MODIFIER_PREFIXES[c5].orEmpty()
    val arrow = ARROW_NAMES[c6] ?: String(charArrayOf(c6.toChar()))
    return modifier + arrow
  }

  private fun readDeleteAlternateSequence(c3: Int): String {
    val c4 = readRawByte() ?: return "escape"
    return if (c4 == ASCII_TILDE) {
      "delete"
    } else {
      String(charArrayOf(c3.toChar(), c4.toChar()))
    }
  }

  private fun readRawByte(): Int? {
    var attempts = 0
    while (attempts <= RAW_READ_MAX_ATTEMPTS) {
      val b = try {
        System.`in`.read()
      } catch (e: IOException) {
        System.err.println("Warning: stdin read failed: ${e.message}")
        -1
      }
      if (b >= 0) {
        return b
      }
      attempts++
      try {
        Thread.sleep(RAW_READ_POLL_DELAY_MS)
      } catch (_: InterruptedException) {
        Thread.currentThread().interrupt()
        return null
      }
    }
    return null
  }

  private fun readKeyFromScanner(): String = try {
    val scanner = Scanner(System.`in`)
    if (!scanner.hasNextLine()) {
      "enter"
    } else {
      val line = scanner.nextLine().trim()
      when {
        line.isEmpty() -> "enter"
        line.length == 1 -> line
        else -> line[0].toString()
      }
    }
  } catch (e: IllegalStateException) {
    System.err.println("Warning: scanner input unavailable: ${e.message}")
    "enter"
  }

  /** Reads a single line of text from [session], returning `"escape"` or `"exit"` on cancellation. */
  internal fun readSingleLine(t: Terminal, session: RawSession): String {
    val typed = StringBuilder()
    while (true) {
      val key = readKey(session)
      when {
        key == "enter" -> {
          return typed.toString().trim()
        }

        key == "escape" -> {
          return "escape"
        }

        key == "ctrl_c" -> {
          return "exit"
        }

        key == "backspace" -> {
          backspaceBuilder(t, typed)
        }

        key.length == 1 -> {
          typed.append(key)
          t.print(key)
        }
      }
    }
  }

  /** Reads a digits-only line from [session], rejecting non-numeric characters inline. */
  internal fun readNumericLine(t: Terminal, session: RawSession): String {
    val typed = StringBuilder()
    while (true) {
      val key = readKey(session)
      when {
        key == "enter" -> {
          return typed.toString().trim()
        }

        key == "escape" -> {
          return "escape"
        }

        key == "ctrl_c" -> {
          return "exit"
        }

        key == "backspace" -> {
          backspaceBuilder(t, typed)
        }

        key.length == 1 && key.toIntOrNull() != null -> {
          typed.append(key)
          t.print(key)
        }

        key.length == 1 -> {
          t.println()
          t.println(red("Invalid: '$key' is not a digit. Only numbers accepted."))
          t.print(brightBlue("Value: "))
        }
      }
    }
  }

  /** Reads an input line from [session] while cycling through [options] on Tab via [onCycle]. */
  internal fun readInputLineWithTab(
    t: Terminal,
    session: RawSession,
    options: List<String>,
    startIndex: Int,
    onCycle: (Int) -> String,
  ): String {
    var cycleIndex = if (startIndex >= 0) {
      startIndex
    } else {
      0
    }
    val typed = StringBuilder()
    while (true) {
      val key = readKey(session)
      when {
        key == "tab" -> {
          cycleIndex = (cycleIndex + 1) % options.size
          val selected = onCycle(cycleIndex)
          t.println()
          t.print(brightBlue("New value (Tab to cycle): " + cyan(bold(selected))))
          typed.clear()
          typed.append(selected)
        }

        key == "enter" -> {
          return typed.toString().trim()
        }

        key == "escape" -> {
          return "escape"
        }

        key == "ctrl_c" -> {
          return "exit"
        }

        key == "backspace" -> {
          backspaceBuilder(t, typed)
        }

        key.length == 1 -> {
          typed.append(key)
          t.print(key)
        }
      }
    }
  }

  private fun backspaceBuilder(t: Terminal, typed: StringBuilder) {
    if (typed.isNotEmpty()) {
      typed.deleteAt(typed.length - 1)
      t.print("\b \b")
    }
  }

  /** Returns the current terminal width from `COLUMNS`, defaulting to 80 columns. */
  internal fun getTerminalWidth(): Int = try {
    System.getenv("COLUMNS")?.toIntOrNull() ?: DEFAULT_TERMINAL_WIDTH
  } catch (e: SecurityException) {
    System.err.println("Warning: cannot read COLUMNS env: ${e.message}")
    DEFAULT_TERMINAL_WIDTH
  }

  /** Returns the current terminal height from `LINES`, defaulting to 24 rows. */
  internal fun getTerminalHeight(): Int = try {
    System.getenv("LINES")?.toIntOrNull() ?: DEFAULT_TERMINAL_HEIGHT
  } catch (e: SecurityException) {
    System.err.println("Warning: cannot read LINES env: ${e.message}")
    DEFAULT_TERMINAL_HEIGHT
  }
}
