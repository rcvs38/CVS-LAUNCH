package com.cvs.launch.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Encrypted administrator storage.
 *
 * The admin password is never stored in clear text. A PBKDF2-HMAC-SHA256 hash
 * (150k iterations, random 16-byte salt) is stored inside
 * EncryptedSharedPreferences (AES-256 SIV key + AES-256 GCM values).
 */
class AdminStore private constructor(context: Context) {

    private val prefs: SharedPreferences = createPrefs(context.applicationContext)

    init {
        if (!prefs.contains(KEY_PASSWORD)) {
            setPassword(DEFAULT_PASSWORD)
        }
    }

    fun verifyPassword(password: String): Boolean {
        val stored = prefs.getString(KEY_PASSWORD, null) ?: return false
        val parts = stored.split(":")
        if (parts.size != 2) return false
        return runCatching {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = parts[1]
            val actual = hash(password, salt)
            MessageDigest.isEqual(
                expected.toByteArray(Charsets.UTF_8),
                actual.toByteArray(Charsets.UTF_8)
            )
        }.getOrDefault(false)
    }

    /** Returns false when the old password is wrong or the new one is too short. */
    fun changePassword(oldPassword: String, newPassword: String): Boolean {
        if (newPassword.length < 4) return false
        if (!verifyPassword(oldPassword)) return false
        setPassword(newPassword)
        return true
    }

    private fun setPassword(password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val encoded = Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + hash(password, salt)
        prefs.edit().putString(KEY_PASSWORD, encoded).apply()
    }

    var githubToken: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TOKEN, value.trim()).apply()

    var savedRepo: String
        get() = prefs.getString(KEY_REPO, "") ?: ""
        set(value) = prefs.edit().putString(KEY_REPO, value.trim()).apply()

    var lastPublishedTag: String
        get() = prefs.getString(KEY_LAST_TAG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_TAG, value.trim()).apply()

    companion object {
        const val DEFAULT_PASSWORD = "1234"
        private const val PREFS_NAME = "cvs_admin_secure"
        private const val KEY_PASSWORD = "password_pbkdf2"
        private const val KEY_TOKEN = "github_token"
        private const val KEY_REPO = "github_repo"
        private const val KEY_LAST_TAG = "last_published_tag"

        @Volatile
        private var instance: AdminStore? = null

        fun get(context: Context): AdminStore =
            instance ?: synchronized(this) {
                instance ?: AdminStore(context).also { instance = it }
            }

        private fun createPrefs(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (t: Throwable) {
                // Extremely rare: keystore unavailable. Keep the admin panel usable
                // instead of crashing; the stored value is still a salted PBKDF2 hash.
                context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }

        private fun hash(password: String, salt: ByteArray): String {
            val spec = PBEKeySpec(password.toCharArray(), salt, 150_000, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = factory.generateSecret(spec).encoded
            spec.clearPassword()
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }
}
