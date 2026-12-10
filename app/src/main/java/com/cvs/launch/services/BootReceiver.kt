package com.cvs.launch.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.util.OverlayPermission

/** Restores the floating split-screen bar after boot / app update when enabled. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val prefs = AppPrefs.get(context)
        if (prefs.overlayEnabled && OverlayPermission.canDraw(context)) {
            runCatching { FloatingControlService.start(context) }
        }
    }
}
