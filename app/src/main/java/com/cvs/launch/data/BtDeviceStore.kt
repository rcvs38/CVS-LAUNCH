package com.cvs.launch.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedBtDevice(
    val name: String,
    val address: String,
    val savedAt: Long,
    val lastConnectedAt: Long,
    val bonded: Boolean
)

/**
 * Persistent list of Bluetooth phones seen by the launcher.
 * SharedPreferences + JSON keeps the feature dependency free and survives
 * process death; connected devices are upserted automatically.
 */
class BtDeviceStore private constructor(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("cvs_bt_devices", Context.MODE_PRIVATE)

    fun all(): List<SavedBtDevice> = parse(sp.getString(KEY_DEVICES, null))
        .sortedWith(compareByDescending<SavedBtDevice> { it.lastConnectedAt }.thenByDescending { it.savedAt })

    fun save(name: String, address: String, bonded: Boolean = true, connectedNow: Boolean = false) {
        if (address.isBlank()) return
        val now = System.currentTimeMillis()
        val list = all().toMutableList()
        val existing = list.indexOfFirst { it.address.equals(address, true) }
        if (existing >= 0) {
            val old = list[existing]
            list[existing] = old.copy(
                name = name.ifBlank { old.name },
                bonded = bonded,
                lastConnectedAt = if (connectedNow || old.lastConnectedAt == 0L) now else old.lastConnectedAt
            )
        } else {
            list += SavedBtDevice(
                name = name.ifBlank { address },
                address = address,
                savedAt = now,
                lastConnectedAt = if (connectedNow) now else 0L,
                bonded = bonded
            )
        }
        persist(list)
    }

    fun markConnected(name: String?, address: String) {
        save(name ?: address, address, bonded = true, connectedNow = true)
    }

    fun remove(address: String) {
        persist(all().filterNot { it.address.equals(address, true) })
    }

    fun syncBonded(devices: List<Triple<String, String, Boolean>>) {
        devices.forEach { (name, address, bonded) ->
            save(name, address, bonded = bonded)
        }
    }

    private fun persist(list: List<SavedBtDevice>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(
                JSONObject()
                    .put("name", d.name)
                    .put("address", d.address)
                    .put("savedAt", d.savedAt)
                    .put("lastConnectedAt", d.lastConnectedAt)
                    .put("bonded", d.bonded)
            )
        }
        sp.edit().putString(KEY_DEVICES, arr.toString()).apply()
    }

    private fun parse(raw: String?): List<SavedBtDevice> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedBtDevice(
                            name = o.optString("name"),
                            address = o.optString("address"),
                            savedAt = o.optLong("savedAt"),
                            lastConnectedAt = o.optLong("lastConnectedAt"),
                            bonded = o.optBoolean("bonded")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val KEY_DEVICES = "devices"

        @Volatile
        private var instance: BtDeviceStore? = null

        fun get(context: Context): BtDeviceStore =
            instance ?: synchronized(this) {
                instance ?: BtDeviceStore(context).also { instance = it }
            }
    }
}
