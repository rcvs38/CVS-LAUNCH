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
            FavoriteCategory.RADIO -> {
                val tools = mutableListOf<InternalTool>()
                
                // 1. Detect Car Original FM Radio (system apps with FM radio capability)
                val fmRadioApp = findCarFmRadioApp(context)
                if (fmRadioApp != null) {
                    tools.add(InternalTool(
                        id = "car_fm_radio",
                        label = context.getString(com.cvs.launch.R.string.car_fm_radio),
                        iconRes = android.R.drawable.ic_media_play,
                        intent = fmRadioApp,
                        isInternal = true
                    ))
                }
                
                // 2. Internal FM Radio intent (fallback)
                tools.add(InternalTool(
                    id = "internal_fm",
                    label = context.getString(com.cvs.launch.R.string.internal_fm_radio),
                    iconRes = android.R.drawable.ic_media_play,
                    intent = Intent("android.intent.action.FM"),
                    isInternal = true
                ))
                
                // 3. Internet Radio
                tools.add(InternalTool(
                    id = "internal_internet_radio",
                    label = context.getString(com.cvs.launch.R.string.internet_radio),
                    iconRes = android.R.drawable.ic_menu_mylocation,
                    intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://radio.garden")),
                    isInternal = true
                ))
                
                // 4. Other radio/music apps from installed apps
                val radioApps = findRadioApps(context)
                tools.addAll(radioApps)
                
                tools
            }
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
                    label = context.getString(com.cvs.launch.R.string.local_usb_player),
                    iconRes = android.R.drawable.ic_media_play,
                    intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(android.net.Uri.parse("content://media/external/audio/media/"), "audio/*"),
                    isInternal = true
                ),
                InternalTool(
                    id = "internal_files",
                    label = context.getString(com.cvs.launch.R.string.file_manager),
                    iconRes = android.R.drawable.ic_menu_agenda,
                    intent = Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"),
                    isInternal = true
                )
            )
            FavoriteCategory.APPS -> emptyList()
        }
    }

    /**
     * Detects car manufacturer's original FM Radio app.
     * Checks for known package names used by car head unit manufacturers.
     */
    private fun findCarFmRadioApp(context: Context): Intent? {
        val pm = context.packageManager
        val carFmRadioPackages = listOf(
            "com.fmradio",
            "com.android.fmradio",
            "com.fyt.fmradio",
            "com.topway.fmradio",
            "com.xyauto.fmradio",
            "com.mcu.fmradio",
            "com.elead.fmradio",
            "com.harman.fmradio",
            "com.bosch.fmradio",
            "com.continental.fmradio",
            "com.delphi.fmradio",
            "com.pioneer.fmradio",
            "com.kenwood.fmradio",
            "com.jvc.fmradio",
            "com.alpine.fmradio",
            "com.clarion.fmradio",
            "com.sony.fmradio",
            "com.panasonic.fmradio",
            "com.visteon.fmradio",
            "com.magneti.fmradio",
            "com.lear.fmradio",
            "com.faurecia.fmradio",
            "com.aytk.fmradio",
            "com.yf.fmradio",
            "com.kld.fmradio",
            "com.roadrover.fmradio",
            "com.auto.fmradio",
            "com.car.fmradio",
            "com.vehicle.fmradio",
            "fm.radio",
            "com.fm.radio",
            "org.fmradio",
            "com.android.fm",
            "com.fm",
            "fm.app"
        )
        
        // First, check known packages
        for (pkg in carFmRadioPackages) {
            try {
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    // Check if it's a system app (pre-installed on car head unit)
                    if ((appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ||
                        (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                        return launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            } catch (e: Exception) {
                // Package not found, continue
            }
        }
        
        // Second, search for any system app with "fmradio", "radio", "mcu", "xyauto", "fyt", "topway" in package name
        val systemApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        for (appInfo in systemApps) {
            val pkg = appInfo.packageName.lowercase()
            val isSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ||
                          (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            
            if (isSystem && (
                pkg.contains("fmradio") ||
                pkg.contains("fm_radio") ||
                pkg.contains("fm.radio") ||
                (pkg.contains("radio") && (pkg.contains("mcu") || pkg.contains("xyauto") || pkg.contains("fyt") || pkg.contains("topway") || pkg.contains("car") || pkg.contains("auto") || pkg.contains("vehicle"))) ||
                pkg.contains("tuner")
            )) {
                try {
                    val launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName)
                    if (launchIntent != null) {
                        return launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }
        
        return null
    }

    /**
     * Finds other radio/music apps installed on the device (non-system, user-installed).
     */
    private fun findRadioApps(context: Context): List<InternalTool> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val radioKeywords = listOf("radio", "radyo", "tuner", "fm_", "fm.", "internetradio", "webradio", "onlineradio", "dab", "dab+")
        val tools = mutableListOf<InternalTool>()
        val seen = mutableSetOf<String>()
        
        val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        for (info in activities) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName
            if (seen.contains(pkg)) continue
            
            val appInfo = try { pm.getApplicationInfo(pkg, 0) } catch (e: Exception) { continue }
            val isSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ||
                          (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            
            // Skip system apps (already handled above), only include user-installed radio apps
            if (isSystem) continue
            
            val label = try { info.loadLabel(pm).toString() } catch (e: Exception) { pkg }
            val lowerLabel = label.lowercase()
            val lowerPkg = pkg.lowercase()
            
            val isRadioApp = radioKeywords.any { kw ->
                lowerLabel.contains(kw) || lowerPkg.contains(kw)
            }
            
            if (isRadioApp) {
                try {
                    val launchIntent = pm.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        tools.add(InternalTool(
                            id = "radio_$pkg",
                            label = label,
                            iconRes = android.R.drawable.ic_media_play,
                            intent = launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            isInternal = false
                        ))
                        seen.add(pkg)
                    }
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }
        
        return tools.sortedBy { it.label.lowercase() }
    }

    data class InternalTool(
        val id: String,
        val label: String,
        val iconRes: Int,
        val intent: Intent,
        val isInternal: Boolean = true
    )
}