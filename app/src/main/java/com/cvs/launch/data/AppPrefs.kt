package com.cvs.launch.data

import android.content.Context
import android.net.Uri
import com.cvs.launch.BuildConfig

/**
 * Plain launcher preferences (non sensitive). Secrets live in [AdminStore]
 * which is backed by EncryptedSharedPreferences.
 */
class AppPrefs private constructor(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var language: String
        get() = sp.getString(KEY_LANGUAGE, "tr") ?: "tr"
        set(value) = sp.edit().putString(KEY_LANGUAGE, value).apply()

    var overlayEnabled: Boolean
        get() = sp.getBoolean(KEY_OVERLAY, false)
        set(value) = sp.edit().putBoolean(KEY_OVERLAY, value).apply()

    var repo: String
        get() = sp.getString(KEY_REPO, BuildConfig.GITHUB_REPO) ?: BuildConfig.GITHUB_REPO
        set(value) = sp.edit().putString(KEY_REPO, repoSlug(value)).apply()

    var lastExternalPackage: String?
        get() = sp.getString(KEY_LAST_PACKAGE, null)
        set(value) = sp.edit().putString(KEY_LAST_PACKAGE, value).apply()

    var splitPrimaryPackage: String?
        get() = sp.getString(KEY_SPLIT_PRIMARY, null)
        set(value) = sp.edit().putString(KEY_SPLIT_PRIMARY, value).apply()

    var splitSecondaryPackage: String?
        get() = sp.getString(KEY_SPLIT_SECONDARY, null)
        set(value) = sp.edit().putString(KEY_SPLIT_SECONDARY, value).apply()

    var autoCheckUpdates: Boolean
        get() = sp.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    var autoCarHotspot: Boolean
        get() = sp.getBoolean(KEY_AUTO_CAR_HOTSPOT, false)
        set(value) = sp.edit().putBoolean(KEY_AUTO_CAR_HOTSPOT, value).apply()

    var lastSpeedKmh: Int
        get() = sp.getInt(KEY_LAST_SPEED, 0)
        set(value) = sp.edit().putInt(KEY_LAST_SPEED, value).apply()

    // Car logo preferences
    var carLogoUri: String?
        get() = sp.getString(KEY_CAR_LOGO_URI, null)
        set(value) = sp.edit().putString(KEY_CAR_LOGO_URI, value).apply()

    var carLogoFolderUri: String?
        get() = sp.getString(KEY_CAR_LOGO_FOLDER_URI, null)
        set(value) = sp.edit().putString(KEY_CAR_LOGO_FOLDER_URI, value).apply()

    fun getFavorites(category: String): List<String> {
        val key = when (category) {
            "radio" -> KEY_FAV_RADIO
            "navi" -> KEY_FAV_NAVI
            "music" -> KEY_FAV_MUSIC
            "apps" -> KEY_FAV_APPS
            else -> return emptyList()
        }
        val csv = sp.getString(key, "") ?: ""
        return if (csv.isBlank()) emptyList() else csv.split(",").filter { it.isNotBlank() }
    }

    fun addFavorite(category: String, packageName: String) {
        val key = when (category) {
            "radio" -> KEY_FAV_RADIO
            "navi" -> KEY_FAV_NAVI
            "music" -> KEY_FAV_MUSIC
            "apps" -> KEY_FAV_APPS
            else -> return
        }
        val current = getFavorites(category)
        if (packageName !in current) {
            sp.edit().putString(key, (current + packageName).joinToString(",")).apply()
        }
    }

    fun removeFavorite(category: String, packageName: String) {
        val key = when (category) {
            "radio" -> KEY_FAV_RADIO
            "navi" -> KEY_FAV_NAVI
            "music" -> KEY_FAV_MUSIC
            "apps" -> KEY_FAV_APPS
            else -> return
        }
        val current = getFavorites(category).filter { it != packageName }
        sp.edit().putString(key, current.joinToString(",")).apply()
    }

    fun toggleFavorite(category: String, packageName: String): Boolean {
        val current = getFavorites(category)
        if (packageName in current) {
            removeFavorite(category, packageName)
            return false
        } else {
            addFavorite(category, packageName)
            return true
        }
    }

    fun isFavorite(category: String, packageName: String): Boolean {
        return packageName in getFavorites(category)
    }

    companion object {
        private const val PREFS_NAME = "cvs_launcher_prefs"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_OVERLAY = "overlay_enabled"
        private const val KEY_REPO = "github_repo"
        private const val KEY_LAST_PACKAGE = "last_external_package"
        private const val KEY_SPLIT_PRIMARY = "split_primary"
        private const val KEY_SPLIT_SECONDARY = "split_secondary"
        private const val KEY_AUTO_UPDATE = "auto_update_check"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_LAST_SPEED = "last_speed"
        private const val KEY_AUTO_CAR_HOTSPOT = "auto_car_hotspot"
        private const val KEY_FAV_RADIO = "fav_radio"
        private const val KEY_FAV_NAVI = "fav_navi"
        private const val KEY_FAV_MUSIC = "fav_music"
        private const val KEY_FAV_APPS = "fav_apps"
        private const val KEY_CAR_LOGO_URI = "car_logo_uri"
        private const val KEY_CAR_LOGO_FOLDER_URI = "car_logo_folder_uri"

        @Volatile
        private var instance: AppPrefs? = null

        fun get(context: Context): AppPrefs =
            instance ?: synchronized(this) {
                instance ?: AppPrefs(context).also { instance = it }
            }

        /** Accepts full URLs or owner/repo and returns a clean "owner/repo" slug. */
        fun repoSlug(input: String): String {
            var value = input.trim()
            value = value.removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .removePrefix("github.com/")
            value = value.removeSuffix(".git")
            value = value.trim('/')
            return if (value.count { it == '/' } >= 1) value else BuildConfig.GITHUB_REPO
        }
    }
}
