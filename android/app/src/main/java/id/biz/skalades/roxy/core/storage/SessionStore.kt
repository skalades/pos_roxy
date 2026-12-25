package id.biz.skalades.roxy.core.storage

import android.content.Context
import com.google.gson.Gson
import id.biz.skalades.roxy.BuildConfig
import id.biz.skalades.roxy.data.model.AppSettingsDto
import id.biz.skalades.roxy.data.model.NavItemDto
import id.biz.skalades.roxy.data.model.UserDto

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
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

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
            .remove(KEY_USER)
            .remove(KEY_NAV)
            .apply()
    }

    companion object {
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_USER = "user"
        private const val KEY_NAV = "navigation"
        private const val KEY_APP_SETTINGS = "app_settings"
        private const val KEY_PRINTER_ADDRESS = "printer_address"
        private const val KEY_PRINTER_NAME = "printer_name"

        fun normalizeBaseUrl(raw: String): String {
            var url = raw.trim()
            if (url.isEmpty()) url = BuildConfig.DEFAULT_BASE_URL
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "https://$url"
            }
            if (!url.endsWith("/")) url += "/"
            return url
        }
    }
}
