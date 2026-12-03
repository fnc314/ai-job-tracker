package dev.fnc314.aijobtracker.frontend.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import io.github.osipxd.security.crypto.encryptedPreferencesDataStore
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.security.GeneralSecurityException

/**
 * Creates the platform-native [SettingsStorage] instance.
 *
 * On Android, this resolves to an Encrypted DataStore instance backed by Android Keystore AEAD.
 */
public actual fun createSettingsStorage(): SettingsStorage {
    val context = ApplicationContextHolder.application
    return if (context != null) {
        AndroidEncryptedDataStoreSettingsStorage(context)
    } else {
        InMemorySettingsStorage()
    }
}

private val encryptedDataStoreDelegate by lazy {
    encryptedPreferencesDataStore(name = "job_tracker_encrypted_prefs")
}

private val Context.encryptedDataStore: DataStore<Preferences>
    get() = encryptedDataStoreDelegate.getValue(this, Context::encryptedDataStore)

/**
 * Android implementation of [SettingsStorage] utilizing Jetpack DataStore backed by
 * hardware-backed Keystore encryption via [encryptedPreferencesDataStore].
 *
 * Includes automatic one-time migration from legacy plaintext [android.content.SharedPreferences].
 */
private class AndroidEncryptedDataStoreSettingsStorage(private val context: Context) : SettingsStorage {

    init {
        migrateLegacySharedPreferencesIfPresent()
    }

    override fun getString(key: String): String? {
        val prefKey = stringPreferencesKey(key)
        return runEncryptedStoreOp(operation = "reading key $key from", fallback = null) {
            runBlocking {
                context.encryptedDataStore.data.map { preferences -> preferences[prefKey] }.firstOrNull()
            }
        }
    }

    override fun putString(key: String, value: String) {
        val prefKey = stringPreferencesKey(key)
        runEncryptedStoreOp(operation = "writing key $key to", fallback = Unit) {
            runBlocking {
                context.encryptedDataStore.edit { preferences ->
                    preferences[prefKey] = value
                }
            }
        }
    }

    private fun migrateLegacySharedPreferencesIfPresent() {
        runEncryptedStoreOp(operation = "migrating legacy preferences into", fallback = Unit) {
            val legacyPrefs = context.getSharedPreferences("job_tracker_prefs", Context.MODE_PRIVATE)
            val allEntries = legacyPrefs.all
            if (allEntries.isNotEmpty()) {
                AppLogger.i("EncryptedDataStore") {
                    "Migrating ${allEntries.size} legacy preferences to EncryptedDataStore..."
                }
                runBlocking {
                    context.encryptedDataStore.edit { preferences ->
                        allEntries.forEach { (k, v) ->
                            if (v is String) {
                                preferences[stringPreferencesKey(k)] = v
                            }
                        }
                    }
                }
                legacyPrefs.edit().clear().apply()
                AppLogger.i("EncryptedDataStore") { "Migration completed and legacy preferences cleared." }
            }
        }
    }

    private inline fun <T> runEncryptedStoreOp(
        operation: String,
        fallback: T,
        block: () -> T,
    ): T = try {
        block()
    } catch (e: IOException) {
        AppLogger.e("EncryptedDataStore") { "I/O error $operation EncryptedDataStore: ${e.message}" }
        fallback
    } catch (e: GeneralSecurityException) {
        AppLogger.e("EncryptedDataStore") { "Security error $operation EncryptedDataStore: ${e.message}" }
        fallback
    } catch (e: IllegalStateException) {
        AppLogger.e("EncryptedDataStore") { "State error $operation EncryptedDataStore: ${e.message}" }
        fallback
    } catch (e: ClassCastException) {
        AppLogger.e("EncryptedDataStore") { "Type error $operation EncryptedDataStore: ${e.message}" }
        fallback
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        AppLogger.w("EncryptedDataStore") { "Interrupted while $operation EncryptedDataStore: ${e.message}" }
        fallback
    }
}

private class InMemorySettingsStorage : SettingsStorage {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
}
