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

    private val ownPackage = appContext.packageName
    private val blockedPackages = setOf("com.android.settings", "com.samsung.android.settings", ownPackage)

    private fun isBlockedPackage(pkg: String?): Boolean = pkg != null && blockedPackages.contains(pkg)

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
        get() {
            val pkg = sp.getString(KEY_SPLIT_PRIMARY, null)
            return if (isBlockedPackage(pkg)) {
                // Clear invalid stored value
                sp.edit().remove(KEY_SPLIT_PRIMARY).apply()
                null
            } else pkg
        }
        set(value) {
            if (isBlockedPackage(value)) {
                // Don't save blocked packages, clear if previously set
                sp.edit().remove(KEY_SPLIT_PRIMARY).apply()
            } else {
                sp.edit().putString(KEY_SPLIT_PRIMARY, value).apply()
            }
        }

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

    var navigationOpenAdjacent: Boolean
        get() = sp.getBoolean(KEY_NAVIGATION_OPEN_ADJACENT, true)
        set(value) = sp.edit().putBoolean(KEY_NAVIGATION_OPEN_ADJACENT, value).apply()

    var onboardingShown: Boolean
        get() = sp.getBoolean(KEY_ONBOARDING_SHOWN, false)
        set(value) = sp.edit().putBoolean(KEY_ONBOARDING_SHOWN, value).apply()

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

    var carLogoBrand: String?
        get() = sp.getString(KEY_CAR_LOGO_BRAND, null)
        set(value) = sp.edit().putString(KEY_CAR_LOGO_BRAND, value).apply()

    // USB / OTG media folder (persisted tree permission is taken separately)
    var usbTreeUri: String?
        get() = sp.getString(KEY_USB_TREE_URI, null)
        set(value) = sp.edit().putString(KEY_USB_TREE_URI, value).apply()

    // Park / find-my-car
    var parkLat: String?
        get() = sp.getString(KEY_PARK_LAT, null)
        set(value) = sp.edit().putString(KEY_PARK_LAT, value).apply()

    var parkLng: String?
        get() = sp.getString(KEY_PARK_LNG, null)
        set(value) = sp.edit().putString(KEY_PARK_LNG, value).apply()

    var parkTime: Long
        get() = sp.getLong(KEY_PARK_TIME, 0L)
        set(value) = sp.edit().putLong(KEY_PARK_TIME, value).apply()

    val hasParkSpot: Boolean
        get() = !parkLat.isNullOrBlank() && !parkLng.isNullOrBlank()

    fun clearParkSpot() {
        sp.edit()
            .remove(KEY_PARK_LAT)
            .remove(KEY_PARK_LNG)
            .remove(KEY_PARK_TIME)
            .apply()
    }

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
        private const val KEY_NAVIGATION_OPEN_ADJACENT = "navigation_open_adjacent"
        private const val KEY_ONBOARDING_SHOWN = "onboarding_shown"
        private const val KEY_FAV_RADIO = "fav_radio"
        private const val KEY_FAV_NAVI = "fav_navi"
        private const val KEY_FAV_MUSIC = "fav_music"
        private const val KEY_FAV_APPS = "fav_apps"
        private const val KEY_CAR_LOGO_URI = "car_logo_uri"
        private const val KEY_CAR_LOGO_FOLDER_URI = "car_logo_folder_uri"
        private const val KEY_CAR_LOGO_BRAND = "car_logo_brand"
        private const val KEY_USB_TREE_URI = "usb_tree_uri"
        private const val KEY_PARK_LAT = "park_lat"
        private const val KEY_PARK_LNG = "park_lng"
        private const val KEY_PARK_TIME = "park_time"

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
