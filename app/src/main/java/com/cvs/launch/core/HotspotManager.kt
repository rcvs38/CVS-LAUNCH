package com.cvs.launch.core

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi

/**
 * Wi-Fi Hotspot / Tethering yönetimi ve hızlı kontrol kartı için yardımcı.
 * Android 10+ güvenlik kısıtlamalarına uygun:
 * - Doğrudan Hotspot açma/yapılandırma izni yoksa sistem ayarlarını aç.
 * - Araç Bluetooth bağlantısında otomatik açma seçeneği için yerel depolama.
 */
object HotspotManager {

    /**
     * Wi-Fi Hotspot'un şu anda açık olup olmadığını kontrol et (yaklaşık).
     * Android 10'dan sonra tam doğruluk için Settings.ACTION_WIRELESS_SETTINGS'e yönlendirme gerekebilir.
     */
    fun isHotspotEnabled(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ için güvenilir yöntem yok; Settings paneli açılır.
            false // Yaklaşık, varsayılan kapalı
        } else {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val method = wifiManager?.javaClass?.getDeclaredMethod("isWifiApEnabled")
            method?.isAccessible = true
            method?.invoke(wifiManager) as? Boolean ?: false
        }
    }.getOrDefault(false)

    /**
     * Taşınabiler Hotspot'u (USB/Wi-Fi/BLUETOOTH tethering) açmak için en uygun Intent'i döndürür.
     * Doğrudan API çağıramıyorsa sistemin Wireless Settings ekranını açar.
     */
    fun openHotspotSettings(context: Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra("expand", "tether")
                }
            } else {
                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            context.startActivity(intent)
        }
    }

    /**
     * Wi-Fi ayarlarını aç.
     */
    fun openWifiSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * Hızlı bağlantı kartında gösterilecek durumları döndürür.
     */
    data class QuickStatus(
        val wifiEnabled: Boolean,
        val hotspotEnabled: Boolean,
        val tetherSupported: Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
    )
}