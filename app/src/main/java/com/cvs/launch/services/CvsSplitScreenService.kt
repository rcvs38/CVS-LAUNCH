package com.cvs.launch.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.cvs.launch.data.AppPrefs

/**
 * AccessibilityService for global split-screen toggle using
 * performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN).
 *
 * Must be declared in AndroidManifest.xml and enabled by the user in
 * Settings > Accessibility > CVS Split Screen Service.
 */
class CvsSplitScreenService : AccessibilityService() {

    companion object {
        const val SERVICE_NAME = "com.cvs.launch.services.CvsSplitScreenService"

        /** Checks if the accessibility service is enabled. */
        fun isEnabled(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            return enabledServices.contains(SERVICE_NAME)
        }

        /** Opens accessibility settings for the user to enable this service. */
        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        /** Toggles split-screen globally if service is enabled. */
        fun toggleSplitScreen(context: Context): Boolean {
            if (!isEnabled(context)) return false
            // The actual toggle is performed by the service instance
            // We send a broadcast or use a static reference
            return CvsSplitScreenServiceHolder.instance?.performToggle() == true
        }
    }

    private var isTogglePending = false

    override fun onCreate() {
        super.onCreate()
        CvsSplitScreenServiceHolder.instance = this
    }

    override fun onDestroy() {
        CvsSplitScreenServiceHolder.instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed for global action
    }

    override fun onInterrupt() {
        // Service interrupted
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val serviceInfo = AccessibilityServiceInfo().apply {
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            eventTypes = AccessibilityEvent.TYPES_ALL_MASK
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
        setServiceInfo(serviceInfo)
    }

    /** Performs the global split-screen toggle action. */
    fun performToggle(): Boolean {
        return try {
            performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Call this from UI to request a toggle. */
    fun requestToggle() {
        isTogglePending = true
        // performGlobalAction must be called on the service's main thread
        // We'll do it immediately since we're on the main thread
        performToggle()
        isTogglePending = false
    }
}

/** Holder for the singleton service instance. */
object CvsSplitScreenServiceHolder {
    @Volatile
    var instance: CvsSplitScreenService? = null
}