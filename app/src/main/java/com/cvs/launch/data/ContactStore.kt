package com.cvs.launch.data

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

data class ContactEntry(
    val name: String,
    val number: String,
    val starred: Boolean = false
)

data class ContactSnapshot(
    val importedAt: Long,
    val contacts: List<ContactEntry>
)

/**
 * Imports the phone address book through ContactsContract (the same data a
 * paired phone synchronises into the device) and keeps a local snapshot so the
 * launcher can show / search / dial contacts offline.
 */
class ContactStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences("cvs_contacts", Context.MODE_PRIVATE)

    fun load(): ContactSnapshot {
        val raw = sp.getString(KEY_CONTACTS, null) ?: return ContactSnapshot(0L, emptyList())
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("contacts") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ContactEntry(
                            name = o.optString("name"),
                            number = o.optString("number"),
                            starred = o.optBoolean("starred")
                        )
                    )
                }
            }
            ContactSnapshot(root.optLong("importedAt"), list)
        }.getOrDefault(ContactSnapshot(0L, emptyList()))
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Reads the device address book. Returns null when permission is missing or
     * the provider could not be queried.
     */
    fun importFromSystem(): ContactSnapshot? {
        if (!hasContactsPermission()) return null
        val resolver: ContentResolver = appContext.contentResolver
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )
        val contacts = LinkedHashMap<String, ContactEntry>()
        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE LOCALIZED ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val number = cursor.getString(numberIdx)?.trim().orEmpty()
                    if (name.isBlank() && number.isBlank()) continue
                    val key = (name + "|" + number).lowercase()
                    if (!contacts.containsKey(key)) {
                        contacts[key] = ContactEntry(
                            name = name.ifBlank { number },
                            number = number,
                            starred = cursor.getInt(starIdx) == 1
                        )
                    }
                }
            }
        }.onFailure { return null }

        val snapshot = ContactSnapshot(System.currentTimeMillis(), contacts.values.toList())
        persist(snapshot)
        return snapshot
    }

    fun search(query: String): List<ContactEntry> {
        val all = load().contacts
        if (query.isBlank()) return all
        val q = query.trim().lowercase()
        return all.filter { it.name.lowercase().contains(q) || it.number.contains(q) }
    }

    private fun persist(snapshot: ContactSnapshot) {
        val arr = JSONArray()
        snapshot.contacts.forEach { c ->
            arr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("number", c.number)
                    .put("starred", c.starred)
            )
        }
        val root = JSONObject()
            .put("importedAt", snapshot.importedAt)
            .put("contacts", arr)
        sp.edit().putString(KEY_CONTACTS, root.toString()).apply()
    }

    companion object {
        private const val KEY_CONTACTS = "snapshot"

        @Volatile
        private var instance: ContactStore? = null

        fun get(context: Context): ContactStore =
            instance ?: synchronized(this) {
                instance ?: ContactStore(context).also { instance = it }
            }
    }
}
