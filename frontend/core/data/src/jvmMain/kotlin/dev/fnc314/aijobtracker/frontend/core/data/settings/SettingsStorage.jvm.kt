package dev.fnc314.aijobtracker.frontend.core.data.settings

import java.security.MessageDigest
import java.util.prefs.Preferences

/**
 * Creates the Desktop JVM [SettingsStorage] backed by [Preferences].
 *
 * @return Platform [SettingsStorage] instance.
 */
public actual fun createSettingsStorage(): SettingsStorage = JvmSettingsStorage()

/**
 * Desktop JVM [SettingsStorage] backed by [Preferences].
 *
 * Keys exceeding [Preferences.MAX_KEY_LENGTH] are hashed with SHA-256 so long cache keys
 * (such as application detail slugs) never trigger [IllegalArgumentException].
 *
 * @property prefs Backing [Preferences] node.
 */
internal class JvmSettingsStorage(
  private val prefs: Preferences = Preferences.userRoot().node("dev/fnc314/tools/jobtracker"),
) : SettingsStorage {

  override fun getString(key: String): String? = prefs.get(normalizeKey(key), null)

  override fun putString(key: String, value: String) {
    prefs.put(normalizeKey(key), value)
    try {
      prefs.flush()
    } catch (_: Exception) {
    }
  }

  private fun normalizeKey(key: String): String {
    if (key.length <= Preferences.MAX_KEY_LENGTH) {
      return key
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    return "sha256:$hex"
  }
}
