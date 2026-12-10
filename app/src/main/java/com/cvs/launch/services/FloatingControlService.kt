package com.cvs.launch.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cvs.launch.MainActivity
import com.cvs.launch.R
import com.cvs.launch.core.AppLauncher
import com.cvs.launch.core.SplitScreenController
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.Lang
import com.cvs.launch.i18n.Strings

/**
 * Floating, draggable split-screen control bar (TYPE_APPLICATION_OVERLAY).
 * It keeps the split / merge controls available above every app, which is the
 * "yüzen kontrol barı" requirement for the launcher.
 */
class FloatingControlService : Service() {

    private var windowManager: WindowManager? = null
    private var barView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val strings: Strings by lazy { Strings(Lang.from(AppPrefs.get(this).language)) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createChannel()
        startForegroundCompat(buildNotification())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        showBar()
        if (launcherForeground) setBarVisible(false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HIDE -> barView?.visibility = View.GONE
            ACTION_SHOW -> {
                if (barView == null) showBar() else barView?.visibility = View.VISIBLE
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        removeBar()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_control),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_control_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FloatingControlService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(getString(R.string.notification_control_title))
            .setContentText(getString(R.string.notification_control_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Kapat / Schließen", stopIntent)
            .build()
    }

    private fun showBar() {
        if (barView != null) {
            barView?.visibility = View.VISIBLE
            return
        }
        val wm = getSystemService(WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(8)
            y = dp(180)
        }
        layoutParams = params

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#0B533B"))
                setStroke(dp(2), Color.parseColor("#050807"))
            }
            elevation = dp(8).toFloat()
            setPadding(dp(4), dp(4), dp(6), dp(4))
        }

        val handle = TextView(this).apply {
            text = "⋮⋮"
            textSize = 16f
            setTextColor(Color.parseColor("#9DFFE0"))
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(2), dp(8), dp(2))
            contentDescription = "Move"
        }
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        handle.setOnTouchListener { _, event ->
            val current = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = current.x
                    startY = current.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    current.x = startX + (event.rawX - downRawX).toInt()
                    current.y = startY + (event.rawY - downRawY).toInt()
                    runCatching { wm.updateViewLayout(bar, current) }
                    true
                }
                else -> true
            }
        }
        bar.addView(handle)

        bar.addView(
            actionButton("◫", strings.split) {
                val prefs = AppPrefs.get(this)
                val primary = prefs.splitPrimaryPackage
                val secondary = prefs.splitSecondaryPackage
                val started = SplitScreenController.splitPair(
                    context = this,
                    primaryPackage = primary,
                    secondaryPackage = secondary,
                    primaryIntent = if (primary == null) AppLauncher.naviIntent(this) else null,
                    secondaryIntent = if (secondary == null) AppLauncher.musicIntent(this) else null
                )
                Toast.makeText(
                    this,
                    if (started) strings.splitPair else strings.noAppFound,
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
        bar.addView(
            actionButton("▣", strings.merge) {
                SplitScreenController.mergeToFullscreen(this)
            }
        )
        bar.addView(
            actionButton("⌂", "Home") {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
        )
        bar.addView(
            actionButton("✕", strings.close) {
                stopSelf()
            }
        )

        barView = bar
        runCatching { wm.addView(bar, params) }
            .onFailure {
                barView = null
                stopSelf()
            }
    }

    private fun actionButton(label: String, description: String, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        val padding = (10 * density).toInt()
        return TextView(this).apply {
            text = label
            textSize = 19f
            setTextColor(Color.parseColor("#F2FFFA"))
            gravity = Gravity.CENTER
            setPadding(padding, padding / 3, padding, padding / 3)
            contentDescription = description
            setOnClickListener { onClick() }
        }
    }

    private fun removeBar() {
        val view = barView ?: return
        runCatching { windowManager?.removeView(view) }
        barView = null
    }

    private fun setBarVisible(visible: Boolean) {
        if (visible) showBar() else barView?.visibility = View.GONE
    }

    companion object {
        private const val CHANNEL_ID = "cvs_floating_control"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_STOP = "com.cvs.launch.STOP_FLOATING_BAR"
        const val ACTION_HIDE = "com.cvs.launch.HIDE_FLOATING_BAR"
        const val ACTION_SHOW = "com.cvs.launch.SHOW_FLOATING_BAR"

        @Volatile
        private var instance: FloatingControlService? = null

        /** True while the launcher activity is in front, so the bar stays hidden there. */
        @Volatile
        var launcherForeground: Boolean = false

        fun start(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, FloatingControlService::class.java)) }
        }

        fun hide(context: Context) {
            instance?.setBarVisible(false)
        }

        fun show(context: Context) {
            instance?.setBarVisible(true)
        }
    }
}
