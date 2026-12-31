package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Persisted desktop authentication session containing the user profile and optional token. */
@Serializable
internal data class StoredSession(
  /** Authenticated user profile details. */
  internal val user: UserAccount,
  /** Optional Firebase custom authentication token returned by the backend. */
  internal val customToken: String? = null,
)

/** Storage abstraction for persisting and clearing desktop authentication sessions. */
internal interface CredentialStore {
  /** Persists the given [session] securely. */
  fun saveSession(session: StoredSession)

  /** Loads the stored authentication session, or returns `null` if unavailable. */
  fun loadSession(): StoredSession?

  /** Removes any persisted authentication session. */
  fun clearSession()
}

/** macOS Keychain-backed [CredentialStore] with an encrypted-file fallback for other OSes. */
internal class KeychainCredentialStore : CredentialStore {
  private val serviceName = "dev.fnc314.aijobtracker.auth"
  private val accountName = "currentUserSession"
  private val isMac = System.getProperty("os.name")?.lowercase()?.contains("mac") == true
  private val fallbackStore by lazy { EncryptedFileCredentialStore() }

  override fun saveSession(session: StoredSession) {
    if (!isMac) {
      fallbackStore.saveSession(session)
      return
    }

    val jsonString = Json.encodeToString(session)
    val deleteProcess = ProcessBuilder(
      "/usr/bin/security",
      "delete-generic-password",
      "-s",
      serviceName,
      "-a",
      accountName,
    ).start()
    deleteProcess.waitFor()

    val addProcess = ProcessBuilder(
      "/usr/bin/security",
      "add-generic-password",
      "-s", serviceName,
      "-a", accountName,
      "-w", jsonString,
      "-U",
    ).start()
    val exitCode = addProcess.waitFor()
    if (exitCode != 0) {
      val error = addProcess.errorStream.bufferedReader().readText()
      System.err.println(
        "KeychainCredentialStore save warning ($exitCode): $error. Falling back to encrypted file store.",
      )
      fallbackStore.saveSession(session)
    }
  }

  override fun loadSession(): StoredSession? {
    if (!isMac) {
      return fallbackStore.loadSession()
    }

    val process = ProcessBuilder(
      "/usr/bin/security",
      "find-generic-password",
      "-s",
      serviceName,
      "-a",
      accountName,
      "-w",
    ).start()

    val exitCode = process.waitFor()
    if (exitCode != 0) {
      return fallbackStore.loadSession()
    }

    val output = process.inputStream.bufferedReader().readText().trim()
    if (output.isBlank()) {
      return fallbackStore.loadSession()
    }

    return try {
      Json.decodeFromString<StoredSession>(output)
    } catch (e: SerializationException) {
      System.err.println(
        "KeychainCredentialStore decode warning: ${e.message}. Falling back to encrypted file store.",
      )
      fallbackStore.loadSession()
    } catch (e: IllegalArgumentException) {
      System.err.println(
        "KeychainCredentialStore payload warning: ${e.message}. Falling back to encrypted file store.",
      )
      fallbackStore.loadSession()
    }
  }

  override fun clearSession() {
    if (isMac) {
      val process = ProcessBuilder(
        "/usr/bin/security",
        "delete-generic-password",
        "-s",
        serviceName,
        "-a",
        accountName,
      ).start()
      process.waitFor()
    }
    fallbackStore.clearSession()
  }
}

/**
 * Fallback credential store for non-macOS systems using AES-GCM encryption with local key protection.
 */
internal class EncryptedFileCredentialStore : CredentialStore {
  private val vaultFile = File(System.getProperty("user.home"), ".config/ai-job-tracker/auth.vault")
  private val secretKey: SecretKey by lazy { getOrCreateKey() }

  private fun getOrCreateKey(): SecretKey {
    val keyFile = File(System.getProperty("user.home"), ".config/ai-job-tracker/.auth.key")
    keyFile.parentFile.mkdirs()
    if (keyFile.exists() && keyFile.length() == AES_KEY_FILE_BYTES) {
      val keyBytes = keyFile.readBytes()
      return SecretKeySpec(keyBytes, "AES")
    }
    val keyGen = KeyGenerator.getInstance("AES")
    keyGen.init(AES_KEY_SIZE_BITS)
    val key = keyGen.generateKey()
    keyFile.writeBytes(key.encoded)
    try {
      keyFile.setReadable(false, false)
      keyFile.setReadable(true, true)
      keyFile.setWritable(false, false)
      keyFile.setWritable(true, true)
    } catch (_: SecurityException) {
    }
    return key
  }

  override fun saveSession(session: StoredSession) {
    val jsonString = Json.encodeToString(session)
    val plainBytes = jsonString.toByteArray(StandardCharsets.UTF_8)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, secretKey)
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plainBytes)

    vaultFile.parentFile.mkdirs()
    vaultFile.outputStream().use { os ->
      os.write(iv.size)
      os.write(iv)
      os.write(encrypted)
    }
  }

  override fun loadSession(): StoredSession? {
    if (!vaultFile.exists() || vaultFile.length() == 0L) {
      return null
    }
    return try {
      val bytes = vaultFile.readBytes()
      if (bytes.isEmpty()) {
        return null
      }
      val ivSize = bytes[0].toInt() and UNSIGNED_BYTE_MASK
      if (ivSize <= 0 || 1 + ivSize >= bytes.size) {
        return null
      }
      val iv = bytes.copyOfRange(1, 1 + ivSize)
      val cipherText = bytes.copyOfRange(1 + ivSize, bytes.size)

      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
      val plainBytes = cipher.doFinal(cipherText)
      val jsonString = String(plainBytes, StandardCharsets.UTF_8)
      Json.decodeFromString<StoredSession>(jsonString)
    } catch (e: IOException) {
      System.err.println("EncryptedFileCredentialStore I/O warning: ${e.message}")
      null
    } catch (e: GeneralSecurityException) {
      System.err.println("EncryptedFileCredentialStore decryption warning: ${e.message}")
      null
    } catch (e: SerializationException) {
      System.err.println("EncryptedFileCredentialStore decode warning: ${e.message}")
      null
    } catch (e: IllegalArgumentException) {
      System.err.println("EncryptedFileCredentialStore payload warning: ${e.message}")
      null
    }
  }

  override fun clearSession() {
    if (vaultFile.exists()) {
      vaultFile.delete()
    }
  }

  private companion object {
    private const val AES_KEY_FILE_BYTES: Long = 32L
    private const val AES_KEY_SIZE_BITS: Int = 256
    private const val GCM_TAG_LENGTH_BITS: Int = 128
    private const val UNSIGNED_BYTE_MASK: Int = 0xFF
  }
}
