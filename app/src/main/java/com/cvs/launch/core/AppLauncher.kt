package com.cvs.launch.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.cvs.launch.data.AppPrefs

enum class MenuTarget { RADIO, NAVI, MUSIC, PHONE, INTERNET, APPS }

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val isSystem: Boolean = false
)

/**
 * Resolves the hardware / dashboard shortcuts to real apps on the device.
 * Every list is ordered by preference; if nothing is installed the UI opens the
 * in-app application picker instead of failing silently.
 */
object AppLauncher {

    private val RADIO_PACKAGES = listOf(
        "com.sec.android.app.fm",
        "com.samsung.android.fmradio",
        "com.android.fmradio",
        "com.mediatek.fmradio",
        "com.huawei.android.fmradio",
        "com.miui.fm",
        "com.miui.fmradio",
        "com.dasaita.fmradio",
        "com.txfm.radio",
        "com.fmradio",
        "com.radio.fmradio",
        "com.nextradioapp.nextradio"
    )

    private val NAVI_PACKAGES = listOf(
        "com.google.android.apps.maps",
        "com.waze",
        "com.yandex.maps",
        "com.navfree.android.OSM.ALL",
        "com.sygic.aura",
        "com.tomtom.gplay.navapp",
        "com.here.app.maps",
        "com.mapfactor.navigator",
        "com.navigon.navigator_checkout_eu"
    )

    private val MUSIC_PACKAGES = listOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.sec.android.app.music",
        "com.google.android.music",
        "com.amazon.mp3",
        "com.apple.android.music",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.soundcloud.android",
        "org.oxycblt.mdplayer"
    )

    private val BROWSER_PACKAGES = listOf(
        "com.android.chrome",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.android.browser"
    )

    private val DIALER_PACKAGES = listOf(
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.dialer",
        "com.oneplus.dialer",
        "com.android.contacts"
    )

    private fun installed(context: Context, packages: List<String>): String? =
        packages.firstOrNull { pkg ->
            val pm = context.packageManager
            pm.getLaunchIntentForPackage(pkg) != null ||
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }

    fun launchTarget(context: Context, target: MenuTarget, split: Boolean = false): Boolean {
        val intent = when (target) {
            MenuTarget.RADIO -> radioIntent(context)
            MenuTarget.NAVI -> naviIntent(context)
            MenuTarget.MUSIC -> musicIntent(context)
            MenuTarget.PHONE -> phoneIntent()
            MenuTarget.INTERNET -> internetIntent(context)
            MenuTarget.APPS -> null
        } ?: return false
        return launchIntent(context, intent, split)
    }

    fun radioIntent(context: Context): Intent? {
        val pkg = installed(context, RADIO_PACKAGES)
        return if (pkg != null) {
            context.packageManager.getLaunchIntentForPackage(pkg)
                ?: Intent(Intent.ACTION_MAIN).setPackage(pkg)
        } else {
            // Some head units expose a generic FM activity
            val probe = Intent("android.intent.action.FM")
            if (context.packageManager.queryIntentActivities(probe, 0).isNotEmpty()) probe else null
        }
    }

    fun naviIntent(context: Context): Intent? {
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pkg = installed(context, NAVI_PACKAGES)
        if (pkg != null) {
            geo.setPackage(pkg)
            if (context.packageManager.resolveActivity(geo, 0) != null) return geo
        }
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (context.packageManager.resolveActivity(generic, 0) != null) generic else {
            val nav = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q="))
            if (context.packageManager.resolveActivity(nav, 0) != null) nav else null
        }
    }

    fun musicIntent(context: Context): Intent? {
        val pkg = installed(context, MUSIC_PACKAGES)
        if (pkg != null) {
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { return it }
        }
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://media/external/audio/media/"), "audio/*")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (context.packageManager.resolveActivity(view, 0) != null) view else null
    }

    private fun phoneIntent(): Intent =
        Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun internetIntent(context: Context): Intent? {
        val pkg = installed(context, BROWSER_PACKAGES)
        if (pkg != null) {
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { return it }
        }
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (context.packageManager.resolveActivity(web, 0) != null) web else null
    }

    fun dialNumber(context: Context, number: String, directCall: Boolean): Boolean {
        val uri = Uri.parse("tel:" + Uri.encode(number))
        val intent = Intent(if (directCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun launchIntent(context: Context, intent: Intent, split: Boolean = false): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.`package`?.let { AppPrefs.get(context).lastExternalPackage = it }
        return SplitScreenController.launchIntent(context, intent, split)
    }

    fun launchPackage(context: Context, packageName: String, split: Boolean = false): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val prefs = AppPrefs.get(context)
        prefs.lastExternalPackage = packageName
        return SplitScreenController.launchIntent(context, launch, split)
    }

    /** All launchable apps, sorted alphabetically by label. */
    fun installedApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val result = mutableListOf<LaunchableApp>()
        val seen = mutableSetOf<String>()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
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

    fun appsForTarget(context: Context, target: MenuTarget): List<LaunchableApp> {
        val all = installedApps(context)
        val keywords = when (target) {
            MenuTarget.RADIO -> listOf("radio", "fm", "tuner")
            MenuTarget.NAVI -> listOf("nav", "map", "waze", "sygic", "tomtom", "here")
            MenuTarget.MUSIC -> listOf("music", "müzik", "musik", "spotify", "player", "audio", "podcast")
            MenuTarget.PHONE -> listOf("phone", "telefon", "dialer", "contacts", "rehber")
            MenuTarget.INTERNET -> listOf("browser", "internet", "chrome", "firefox", "web")
            MenuTarget.APPS -> emptyList()
        }
        if (keywords.isEmpty()) return all
        val filtered = all.filter { app ->
            val haystack = (app.label + " " + app.packageName).lowercase()
            keywords.any { haystack.contains(it) }
        }
        return if (filtered.isEmpty()) all else filtered
    }

    fun openBluetoothSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
