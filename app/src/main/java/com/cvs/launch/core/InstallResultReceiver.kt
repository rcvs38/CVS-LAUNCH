package com.cvs.launch.core

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.Lang
import com.cvs.launch.i18n.Strings

/**
 * Receives PackageInstaller session results and forwards the mandatory user
 * confirmation screen (STATUS_PENDING_USER_ACTION) so OTA updates finish.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val strings = Strings(Lang.from(AppPrefs.get(context).language))
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                        .onFailure { Toast.makeText(context, strings.error, Toast.LENGTH_LONG).show() }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(context, strings.installStarted, Toast.LENGTH_LONG).show()
            }
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_ABORTED,
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Toast.makeText(
                    context,
                    strings.error + (message?.let { ": $it" } ?: ""),
                    Toast.LENGTH_LONG
                ).show()
            }
            else -> Unit
        }
        // Touch the PendingIntent constant so lint keeps the mutable flag intent path.
        @Suppress("UNUSED_VARIABLE")
        val noop: Int = PendingIntent.FLAG_UPDATE_CURRENT
    }
}
