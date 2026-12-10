package com.cvs.launch

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.widget.Toast
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.data.BtDeviceStore
import com.cvs.launch.services.FloatingControlService
import com.cvs.launch.util.OverlayPermission
import com.cvs.launch.util.Permissions
import com.cvs.launch.core.HotspotManager
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!Permissions.hasBluetoothConnect(context)) return
            @Suppress("DEPRECATION")
            val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                ?: return
            val store = BtDeviceStore.get(context)
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val name = runCatching { device.name }.getOrNull()
                    store.markConnected(name, device.address)
                    // Araç Bluetooth bağlandığında Hotspot açma
                    val prefs = AppPrefs.get(context)
                    if (prefs.autoCarHotspot) {
                        launchAutoHotspot(context)
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                    if (bondState == BluetoothDevice.BOND_BONDED) {
                        val name = runCatching { device.name }.getOrNull()
                        store.save(name ?: device.address, device.address, bonded = true)
                    }
                }
            }
        }
    }

    private fun launchAutoHotspot(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Toast.makeText(context, R.string.hotspot_auto_starting, Toast.LENGTH_SHORT).show()
            HotspotManager.openHotspotSettings(context)
        } else {
            // Eski API'ler için Hotspot açma denemesi
            runCatching {
                Toast.makeText(context, R.string.hotspot_auto_starting, Toast.LENGTH_SHORT).show()
                HotspotManager.openHotspotSettings(context)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val language = AppPrefs.get(newBase).language
        val locale = if (language == "de") Locale.GERMANY else Locale("tr", "TR")
        val config = Configuration(newBase.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Tam ekran immersive mode - yatay ekran için optimize
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            CVSApp(this)
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override fun onStop() {
        runCatching { unregisterReceiver(bluetoothReceiver) }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        FloatingControlService.launcherForeground = true
        syncBondedDevices()
        startFloatingBarIfEnabled()
        if (AppPrefs.get(this).overlayEnabled) {
            FloatingControlService.hide(this)
        }
    }

    override fun onPause() {
        FloatingControlService.launcherForeground = false
        if (AppPrefs.get(this).overlayEnabled) {
            FloatingControlService.show(this)
        }
        super.onPause()
    }

    private fun syncBondedDevices() {
        if (!Permissions.hasBluetoothConnect(this)) return
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
        runCatching {
            adapter.bondedDevices?.forEach { device ->
                BtDeviceStore.get(this).save(
                    name = device.name ?: device.address,
                    address = device.address,
                    bonded = true
                )
            }
        }
    }

    private fun startFloatingBarIfEnabled() {
        if (AppPrefs.get(this).overlayEnabled && OverlayPermission.canDraw(this)) {
            runCatching { FloatingControlService.start(this) }
        }
    }
}
