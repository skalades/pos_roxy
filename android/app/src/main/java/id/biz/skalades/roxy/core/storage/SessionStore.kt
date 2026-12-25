package id.biz.skalades.roxy.core.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import id.biz.skalades.roxy.BuildConfig
import id.biz.skalades.roxy.data.model.AppSettingsDto
import id.biz.skalades.roxy.data.model.NavItemDto
import id.biz.skalades.roxy.data.model.UserDto
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("roxy_session", Context.MODE_PRIVATE)
    private val gson = Gson()

    var baseUrl: String
        get() {
            val saved = prefs.getString(KEY_BASE_URL, null)
            if (saved.isNullOrBlank() || saved.contains("10.0.2.2")) {
                return normalizeBaseUrl(BuildConfig.DEFAULT_BASE_URL)
            }
            return normalizeBaseUrl(saved)
        }
        set(value) = prefs.edit().putString(KEY_BASE_URL, normalizeBaseUrl(value)).apply()

    var token: String?
        get() {
            val encrypted = prefs.getString(KEY_TOKEN_ENC, null)
            if (!encrypted.isNullOrBlank()) {
                return decryptToken(encrypted)
            }
            // Migrate legacy plaintext token if present
            val legacy = prefs.getString(KEY_TOKEN, null)
            if (!legacy.isNullOrBlank()) {
                token = legacy
                return legacy
            }
            return null
        }
        set(value) {
            val editor = prefs.edit().remove(KEY_TOKEN)
            if (value.isNullOrBlank()) {
                editor.remove(KEY_TOKEN_ENC)
            } else {
                val enc = encryptToken(value)
                if (enc != null) {
                    editor.putString(KEY_TOKEN_ENC, enc)
                } else {
                    // Fallback only if Keystore is unavailable on a broken ROM
                    editor.putString(KEY_TOKEN, value)
                }
            }
            editor.apply()
        }

    var printerAddress: String?
        get() = prefs.getString(KEY_PRINTER_ADDRESS, null)
        set(value) = prefs.edit().putString(KEY_PRINTER_ADDRESS, value).apply()

    var printerName: String?
        get() = prefs.getString(KEY_PRINTER_NAME, null)
        set(value) = prefs.edit().putString(KEY_PRINTER_NAME, value).apply()

    fun saveUser(user: UserDto?) {
        prefs.edit().putString(KEY_USER, user?.let { gson.toJson(it) }).apply()
    }

    fun getUser(): UserDto? {
        val raw = prefs.getString(KEY_USER, null) ?: return null
        return runCatching { gson.fromJson(raw, UserDto::class.java) }.getOrNull()
    }

    fun saveNavigation(items: List<NavItemDto>) {
        prefs.edit().putString(KEY_NAV, gson.toJson(items)).apply()
    }

    fun getNavigation(): List<NavItemDto> {
        val raw = prefs.getString(KEY_NAV, null) ?: return emptyList()
        return runCatching {
            gson.fromJson(raw, Array<NavItemDto>::class.java)?.toList() ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun saveAppSettings(settings: AppSettingsDto?) {
        prefs.edit().putString(KEY_APP_SETTINGS, settings?.let { gson.toJson(it) }).apply()
    }

    fun getAppSettings(): AppSettingsDto? {
        val raw = prefs.getString(KEY_APP_SETTINGS, null) ?: return null
        return runCatching { gson.fromJson(raw, AppSettingsDto::class.java) }.getOrNull()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_TOKEN_ENC)
            .remove(KEY_USER)
            .remove(KEY_NAV)
            .apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptToken(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        "$ivB64:$dataB64"
    }.getOrNull()

    private fun decryptToken(encoded: String): String? = runCatching {
        val parts = encoded.split(":")
        if (parts.size != 2) return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_TOKEN_ENC = "token_enc"
        private const val KEY_USER = "user"
        private const val KEY_NAV = "navigation"
        private const val KEY_APP_SETTINGS = "app_settings"
        private const val KEY_PRINTER_ADDRESS = "printer_address"
        private const val KEY_PRINTER_NAME = "printer_name"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "roxy_session_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

        private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

        fun isValidBaseUrl(raw: String): Boolean {
            val normalized = normalizeBaseUrl(raw)
            return runCatching {
                val uri = URI(normalized)
                val host = uri.host?.lowercase() ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                when (scheme) {
                    "https" -> host.isNotBlank()
                    "http" -> host in LOCAL_HOSTS
                    else -> false
                }
            }.getOrDefault(false)
        }

        fun normalizeBaseUrl(raw: String): String {
            var url = raw.trim()
            if (url.isEmpty()) url = BuildConfig.DEFAULT_BASE_URL
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                url = "https://$url"
            }
            if (!url.endsWith("/")) url += "/"
            return url
        }
    }
}
