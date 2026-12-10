package com.cvs.launch.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.cvs.launch.core.LaunchableApp

/**
 * Centralized repository for fetching ALL installed apps (CATEGORY_LAUNCHER)
 * with caching and category-specific favorite management.
 */
object AllAppsRepository {

    /** Fetches all launchable apps (synchronous, for immediate UI needs). */
    @Suppress("DEPRECATION")
    fun fetchAllApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val result = mutableListOf<LaunchableApp>()
        val seen = mutableSetOf<String>()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        infos.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            val pkg = activity.packageName
            if (pkg == ownPackage || !seen.add(pkg)) return@forEach
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            result += LaunchableApp(
                label = label.ifBlank { pkg },
                packageName = pkg
            )
        }
        return result.sortedBy { it.label.lowercase() }
    }

    // --- FAVORITES MANAGEMENT ---

    enum class FavoriteCategory { RADIO, NAVI, MUSIC, APPS }

    private fun categoryToString(category: FavoriteCategory): String = when (category) {
        FavoriteCategory.RADIO -> "radio"
        FavoriteCategory.NAVI -> "navi"
        FavoriteCategory.MUSIC -> "music"
        FavoriteCategory.APPS -> "apps"
    }

    /** Gets favorite package names for a specific category. */
    fun getFavorites(context: Context, category: FavoriteCategory): List<String> {
        val prefs = AppPrefs.get(context)
        return prefs.getFavorites(categoryToString(category))
    }

    /** Adds a package to favorites for a category. */
    fun addFavorite(context: Context, category: FavoriteCategory, packageName: String) {
        val prefs = AppPrefs.get(context)
        prefs.addFavorite(categoryToString(category), packageName)
    }

    /** Removes a package from favorites for a category. */
    fun removeFavorite(context: Context, category: FavoriteCategory, packageName: String) {
        val prefs = AppPrefs.get(context)
        prefs.removeFavorite(categoryToString(category), packageName)
    }

    /** Toggles favorite state. Returns true if now favorited. */
    fun toggleFavorite(context: Context, category: FavoriteCategory, packageName: String): Boolean {
        val prefs = AppPrefs.get(context)
        return prefs.toggleFavorite(categoryToString(category), packageName)
    }

    /** Checks if a package is favorited for a category. */
    fun isFavorite(context: Context, category: FavoriteCategory, packageName: String): Boolean {
        val prefs = AppPrefs.get(context)
        return prefs.isFavorite(categoryToString(category), packageName)
    }

    /** Gets favorite apps (LaunchableApp objects) for a category. */
    fun getFavoriteApps(context: Context, category: FavoriteCategory): List<LaunchableApp> {
        val allApps = fetchAllApps(context)
        val favPackages = getFavorites(context, category)
        return allApps.filter { it.packageName in favPackages }
            .sortedBy { favPackages.indexOf(it.packageName) }
    }

    /** Gets category-specific internal/favorite tools for the top section. */
    fun getInternalTools(context: Context, category: FavoriteCategory): List<InternalTool> {
        return when (category) {
            FavoriteCategory.RADIO -> listOf(
                InternalTool(
                    id = "internal_fm",
                    label = "Dahili FM Radyo",
                    iconRes = android.R.drawable.ic_media_play,
                    intent = Intent("android.intent.action.FM"),
                    isInternal = true
                ),
                InternalTool(
                    id = "internal_internet_radio",
                    label = "İnternet Radyosu",
                    iconRes = android.R.drawable.ic_menu_mylocation,
                    intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://radio.garden")),
                    isInternal = true
                )
            )
            FavoriteCategory.NAVI -> listOf(
                InternalTool(
                    id = "internal_maps",
                    label = "Google Haritalar",
                    iconRes = android.R.drawable.ic_menu_mylocation,
                    intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=")).setPackage("com.google.android.apps.maps"),
                    isInternal = true
                ),
                InternalTool(
                    id = "internal_waze",
                    label = "Waze",
                    iconRes = android.R.drawable.ic_menu_compass,
                    intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=")).setPackage("com.waze"),
                    isInternal = true
                )
            )
            FavoriteCategory.MUSIC -> listOf(
                InternalTool(
                    id = "internal_local_player",
                    label = "Dahili & USB Oynatıcı",
                    iconRes = android.R.drawable.ic_media_play,
                    intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(android.net.Uri.parse("content://media/external/audio/media/"), "audio/*"),
                    isInternal = true
                ),
                InternalTool(
                    id = "internal_files",
                    label = "Dosya Yöneticisi",
                    iconRes = android.R.drawable.ic_menu_agenda,
                    intent = Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"),
                    isInternal = true
                )
            )
            FavoriteCategory.APPS -> emptyList()
        }
    }

    data class InternalTool(
        val id: String,
        val label: String,
        val iconRes: Int,
        val intent: Intent,
        val isInternal: Boolean = true
    )
}