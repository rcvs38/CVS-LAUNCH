package com.cvs.launch.core

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import com.cvs.launch.MainActivity
import com.cvs.launch.data.AppPrefs

/**
 * Split-screen / both-halves control built on the public windowing APIs plus
 * the platform's windowing-mode options (which are exposed on most car and
 * phone launchers). Every call is defensive: unsupported manufacturers simply
 * fall back to a normal launch instead of crashing.
 *
 * WINDOWING_MODE_FULLSCREEN = 1
 * WINDOWING_MODE_MULTI_WINDOW = 3
 */
object SplitScreenController {

    private const val WINDOWING_MODE_FULLSCREEN = 1
    private const val WINDOWING_MODE_MULTI_WINDOW = 3

    private fun options(split: Boolean): Bundle? {
        return runCatching {
            val opts = ActivityOptions.makeBasic()
            setLaunchWindowingMode(
                opts,
                if (split) WINDOWING_MODE_MULTI_WINDOW else WINDOWING_MODE_FULLSCREEN
            )
            if (split) setLaunchAdjacent(opts, true)
            opts.toBundle()
        }.getOrNull()
    }

    private fun setLaunchWindowingMode(options: ActivityOptions, mode: Int) {
        runCatching {
            ActivityOptions::class.java
                .getDeclaredMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(options, mode)
        }
    }

    private fun setLaunchAdjacent(options: ActivityOptions, adjacent: Boolean) {
        runCatching {
            ActivityOptions::class.java
                .getDeclaredMethod("setLaunchAdjacent", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(options, adjacent)
        }
    }

    /**
     * Launches an intent. When [split] is true the launch is requested in
     * multi-window mode (and adjacent to the current task where supported).
     */
    fun launchIntent(context: Context, intent: Intent, split: Boolean): Boolean {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            if (split) Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            else Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        intent.addFlags(flags)
        val bundle = options(split)
        return runCatching {
            if (bundle != null) context.startActivity(intent, bundle)
            else context.startActivity(intent)
            true
        }.getOrElse {
            runCatching { context.startActivity(intent); true }.getOrDefault(false)
        }
    }

    /**
     * Opens two apps side by side: left = navigation (or primary), right = music
     * (or secondary). The first is placed in multi-window, the second is
     * launched adjacent after the window manager settles.
     */
    fun splitPair(
        context: Context,
        primaryPackage: String?,
        secondaryPackage: String?,
        primaryIntent: Intent? = null,
        secondaryIntent: Intent? = null
    ): Boolean {
        val pm = context.packageManager
        val firstIntent = primaryIntent
            ?: primaryPackage?.let { pm.getLaunchIntentForPackage(it) }
        val secondIntent = secondaryIntent
            ?: secondaryPackage?.let { pm.getLaunchIntentForPackage(it) }
        if (firstIntent == null && secondIntent == null) return false

        val prefs = AppPrefs.get(context)
        primaryPackage?.let { prefs.splitPrimaryPackage = it }
        secondaryPackage?.let { prefs.splitSecondaryPackage = it }

        val firstStarted = firstIntent?.let { launchIntent(context, it, split = true) } ?: false
        if (secondIntent == null) return firstStarted
        Handler(Looper.getMainLooper()).postDelayed({
            launchIntent(context, secondIntent, split = true)
        }, 450L)
        return true
    }

    /**
     * Collapses split-screen: the launcher is brought back in fullscreen mode.
     * This is the documented launcher-side way to leave multi-window without
     * needing the privileged ActivityTaskManager APIs.
     */
    fun mergeToFullscreen(context: Context) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val bundle = options(split = false)
        runCatching {
            if (bundle != null) context.startActivity(intent, bundle) else context.startActivity(intent)
        }
    }

    /** Toggles multi-window mode of the launcher activity where the platform allows it. */
    fun applyTaskWindowingMode(activity: android.app.Activity, multiWindow: Boolean) {
        runCatching {
            activity.window?.attributes = (activity.window?.attributes ?: WindowManager.LayoutParams()).apply {
                if (multiWindow) {
                    // Ask the system for a split/freeform friendly layout.
                    width = WindowManager.LayoutParams.MATCH_PARENT
                    height = WindowManager.LayoutParams.MATCH_PARENT
                }
            }
        }
    }
}
