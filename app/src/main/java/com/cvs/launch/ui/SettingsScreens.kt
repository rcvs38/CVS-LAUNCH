package com.cvs.launch.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvs.launch.core.AppLauncher
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.data.BtDeviceStore
import com.cvs.launch.data.ContactEntry
import com.cvs.launch.data.ContactStore
import com.cvs.launch.data.SavedBtDevice
import com.cvs.launch.i18n.Lang
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.BackHeader
import com.cvs.launch.ui.components.CvsButton
import com.cvs.launch.ui.components.CvsSwitchRow
import com.cvs.launch.ui.components.CvsTextField
import com.cvs.launch.ui.components.InfoText
import com.cvs.launch.ui.components.PillButton
import com.cvs.launch.ui.components.ScreenScaffold
import com.cvs.launch.ui.components.SectionCard
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.util.Format
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun SettingsScreen(
    lang: Lang,
    onLanguage: (Lang) -> Unit,
    overlayEnabled: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onSplitPair: () -> Unit,
    onMerge: () -> Unit,
    onChooseSplitApps: () -> Unit,
    splitPairLabel: String,
    bluetoothCount: Int,
    contactCount: Int,
    onBluetooth: () -> Unit,
    onContacts: () -> Unit,
    onAdmin: () -> Unit,
    onBack: () -> Unit,
    isDefaultLauncher: Boolean,
    onSetDefaultLauncher: () -> Unit,
    onRequestPermissions: () -> Unit,
    missingPermissions: Int,
    versionName: String,
    repo: String,
    autoCarHotspot: Boolean
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    ScreenScaffold(
        title = strings.settings,
        subtitle = strings.appName,
        onBack = onBack
    ) {
        SectionCard(title = strings.language, icon = Icons.Filled.Language) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = strings.turkish,
                    selected = lang == Lang.TR,
                    onClick = { onLanguage(Lang.TR) },
                    modifier = Modifier.weight(1f)
                )
                PillButton(
                    text = strings.german,
                    selected = lang == Lang.DE,
                    onClick = { onLanguage(Lang.DE) },
                    modifier = Modifier.weight(1f)
                )
            }
            InfoText("Türkçe / Deutsch — anında / sofort")
        }

        SectionCard(title = strings.splitScreen, icon = Icons.Filled.Settings) {
            InfoText(strings.splitHint)
            InfoText(strings.splitPairHint)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CvsButton(
                    text = strings.splitPair,
                    onClick = onSplitPair,
                    icon = Icons.Filled.VerifiedUser,
                    modifier = Modifier.weight(1f),
                    accent = true,
                    compact = true
                )
                CvsButton(
                    text = strings.merge,
                    onClick = onMerge,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 12.dp)
                    .clickable(onClick = onChooseSplitApps)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(strings.chooseApp, color = Cvs.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(splitPairLabel, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.Add, null, tint = Cvs.Mint, modifier = Modifier.size(20.dp))
            }
            CvsSwitchRow(
                title = strings.floatingBar,
                description = strings.floatingBarHint,
                checked = overlayEnabled,
                onCheckedChange = onToggleOverlay
            )
        }

        SectionCard(title = strings.connection, icon = Icons.Filled.Bluetooth) {
            NavigationRow(
                icon = Icons.Filled.Bluetooth,
                title = strings.bluetoothDevices,
                subtitle = "$bluetoothCount",
                onClick = onBluetooth
            )
            NavigationRow(
                icon = Icons.Filled.Contacts,
                title = strings.contacts,
                subtitle = "$contactCount",
                onClick = onContacts
            )
        }

        SectionCard(title = strings.system, icon = Icons.Filled.Settings) {
            Column {
                Text(strings.defaultLauncher, color = Cvs.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (isDefaultLauncher) strings.granted else strings.denied,
                    color = if (isDefaultLauncher) Cvs.Mint else Cvs.Amber,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(6.dp))
                CvsButton(
                    text = strings.setAsHome,
                    onClick = onSetDefaultLauncher,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
            InfoText(strings.defaultLauncherHint)

            CvsSwitchRow(
                title = strings.autoCarHotspot,
                description = strings.autoCarHotspotHint,
                checked = autoCarHotspot,
                onCheckedChange = { AppPrefs.get(context).autoCarHotspot = it }
            )
            // Multi-Window button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 12.dp)
                    .clickable(onClick = {
                        val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
                        val intent = if (isSamsung) {
                            // Samsung: try Advanced Features / Labs screen
                            Intent("com.android.settings.ADVANCED_FEATURES_SETTINGS")
                                .setPackage("com.android.settings")
                        } else {
                            // Generic: open system settings
                            Intent(Settings.ACTION_SETTINGS)
                        }
                        // Verify the intent can be resolved before launching
                        if (context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } else {
                            // Fallback to generic settings
                            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(fallback)
                        }
                    })
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Settings, null, tint = Cvs.Mint, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(strings.multiWindow, color = Cvs.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true))
                            strings.multiWindowHint
                        else
                            strings.multiWindowHintGeneric,
                        color = Cvs.TextDim,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text("›", color = Cvs.Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            InfoText(strings.defaultLauncherHint)
            Column {
                Text(strings.permissions, color = Cvs.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (missingPermissions == 0) strings.granted else "${strings.permissionsMissing}: $missingPermissions",
                    color = if (missingPermissions == 0) Cvs.Mint else Cvs.Amber,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(6.dp))
                CvsButton(
                    text = strings.grant,
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
        }

        SectionCard(title = strings.admin, icon = Icons.Filled.Lock) {
            NavigationRow(
                icon = Icons.Filled.Lock,
                title = strings.adminPanel,
                subtitle = strings.adminHint,
                onClick = onAdmin
            )
        }

        SectionCard(title = strings.about, icon = Icons.Filled.Person) {
            Row {
                Text(strings.version, color = Cvs.TextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(versionName, color = Cvs.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row {
                Text(strings.repository, color = Cvs.TextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(repo, color = Cvs.Mint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            InfoText("CVS-LAUNCH · Car Launcher · Android")
        }
    }
}

@Composable
private fun NavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Cvs.Mint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Cvs.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = Cvs.Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BluetoothScreen(
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val store = remember { BtDeviceStore.get(context) }
    var devices by remember { mutableStateOf(store.all()) }
    var connected by remember { mutableStateOf(emptySet<String>()) }
    var btEnabled by remember { mutableStateOf(false) }
    var pendingForget by remember { mutableStateOf<SavedBtDevice?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val hasBtPermission = Permissions.hasBluetoothConnect(context)

    fun refresh() {
        devices = store.all()
        btEnabled = runCatching { BluetoothAdapter.getDefaultAdapter()?.isEnabled == true }.getOrDefault(false)
        connected = if (hasBtPermission) runCatching {
            val manager = context.getSystemService(BluetoothManager::class.java)
            (manager?.getConnectedDevices(BluetoothProfile.GATT).orEmpty() +
                manager?.getConnectedDevices(BluetoothProfile.GATT_SERVER).orEmpty())
                .map { it.address }
                .toSet()
        }.getOrDefault(emptySet()) else emptySet()
    }

    LaunchedEffect(refreshTick) { refresh() }

    ScreenScaffold(
        title = strings.bluetoothDevices,
        subtitle = strings.bluetooth,
        onBack = onBack
    ) {
        if (!hasBtPermission) {
            SectionCard(title = strings.permissions, icon = Icons.Filled.Bluetooth) {
                InfoText(strings.bluetoothPermissionNeeded)
                CvsButton(
                    text = strings.grant,
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth(),
                    accent = true
                )
            }
        }
        SectionCard(title = strings.bluetooth, icon = Icons.Filled.Bluetooth) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (btEnabled) strings.connected else strings.bluetoothDisabled,
                        color = if (btEnabled) Cvs.Mint else Cvs.Amber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(strings.addDeviceHint, color = Cvs.TextDim, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
            CvsButton(
                text = strings.scanAndSave,
                icon = Icons.Filled.Refresh,
                onClick = {
                    if (!hasBtPermission) {
                        Toast.makeText(context, strings.bluetoothPermissionNeeded, Toast.LENGTH_SHORT).show()
                        return@CvsButton
                    }
                    val adapter = BluetoothAdapter.getDefaultAdapter()
                    val bonded = runCatching {
                        adapter?.bondedDevices?.map {
                            Triple(it.name ?: it.address, it.address, true)
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                    if (bonded.isEmpty()) {
                        Toast.makeText(context, strings.noSavedDevices, Toast.LENGTH_SHORT).show()
                    } else {
                        store.syncBonded(bonded)
                        Toast.makeText(context, "${strings.saved} (${bonded.size})", Toast.LENGTH_SHORT).show()
                    }
                    refreshTick++
                },
                modifier = Modifier.fillMaxWidth(),
                accent = true,
                compact = true
            )
            CvsButton(
                text = strings.openBluetoothSettings,
                onClick = { AppLauncher.openBluetoothSettings(context) },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
            if (!btEnabled && hasBtPermission) {
                CvsButton(
                    text = strings.enableBluetooth,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
        }

        SectionCard(title = strings.savedDevices, icon = Icons.Filled.Bluetooth) {
            if (devices.isEmpty()) {
                InfoText(strings.noSavedDevices)
            } else {
                devices.forEach { device ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glossySurface(corner = 12.dp)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Phone, null, tint = Cvs.Mint, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                device.name,
                                color = Cvs.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                device.address,
                                color = Cvs.TextDim,
                                fontSize = 9.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (device.address in connected) Cvs.Mint else Cvs.TextDim)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (device.address in connected) strings.connected else strings.notConnected,
                                    color = if (device.address in connected) Cvs.Mint else Cvs.TextDim,
                                    fontSize = 8.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${strings.savedAt}: ${Format.dateShort(device.savedAt)}",
                                    color = Cvs.TextDim,
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0x33FF5C5C))
                                .clickable { pendingForget = device },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Delete, strings.forgetDevice, tint = Cvs.Danger, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            InfoText(strings.addDeviceHint)
        }
    }

    pendingForget?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingForget = null },
            containerColor = Cvs.Emerald,
            titleContentColor = Cvs.Mint,
            textContentColor = Cvs.White,
            title = { Text(strings.forgetDevice) },
            text = { Text("${device.name}\n${device.address}\n\n${strings.forgetConfirm}") },
            confirmButton = {
                TextButton(onClick = {
                    forgetBtDevice(context, store, device.address).also { systemRemoved ->
                        Toast.makeText(
                            context,
                            if (systemRemoved) strings.forgot else strings.unpairFailed,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    pendingForget = null
                    refreshTick++
                }) {
                    Text(strings.delete, color = Cvs.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForget = null }) {
                    Text(strings.cancel, color = Cvs.TextDim)
                }
            }
        )
    }
}

private fun forgetBtDevice(context: Context, store: BtDeviceStore, address: String): Boolean {
    store.remove(address)
    if (!Permissions.hasBluetoothConnect(context)) return false
    return runCatching {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return false
        val device: BluetoothDevice = adapter.getRemoteDevice(address)
        val method = BluetoothDevice::class.java.getMethod("removeBond")
        method.isAccessible = true
        method.invoke(device) as? Boolean ?: false
    }.getOrDefault(false)
}

@Composable
fun ContactsScreen(
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val store = remember { ContactStore.get(context) }
    var snapshot by remember { mutableStateOf(store.load()) }
    var query by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var permissionTick by remember { mutableIntStateOf(0) }
    var hasPermission by remember { mutableStateOf(Permissions.hasContacts(context)) }
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        hasPermission = Permissions.hasContacts(context)
        permissionTick++
    }

    LaunchedEffect(permissionTick) {
        hasPermission = Permissions.hasContacts(context)
        if (hasPermission) snapshot = store.load()
    }

    val filtered = remember(query, snapshot) {
        if (query.isBlank()) snapshot.contacts
        else snapshot.contacts.filter {
            it.name.lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault())) ||
                it.number.contains(query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        BackHeader(title = strings.contacts, subtitle = "${snapshot.contacts.size}", onBack = onBack)
        Spacer(Modifier.height(10.dp))

        if (!hasPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 16.dp)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(strings.contactPermissionNeeded, color = Cvs.Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    InfoText(strings.contactsHint)
                }
                CvsButton(
                    text = strings.grant,
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= 23) {
                            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        } else {
                            onRequestPermissions()
                        }
                    },
                    compact = true,
                    accent = true
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glossySurface(corner = 16.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(strings.importContacts, color = Cvs.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (snapshot.importedAt > 0) "${strings.importedAt}: ${Format.date(snapshot.importedAt)}"
                    else strings.contactsHint,
                    color = Cvs.TextDim,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (importing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = Cvs.Mint,
                    strokeWidth = 2.dp
                )
            } else {
                CvsButton(
                    text = strings.importAction,
                    icon = Icons.Filled.Refresh,
                    onClick = {
                        if (!hasPermission) {
                            onRequestPermissions()
                        } else {
                            importing = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { store.importFromSystem() }
                                importing = false
                                if (result != null) {
                                    snapshot = result
                                    Toast.makeText(
                                        context,
                                        "${strings.contactsImported} (${result.contacts.size})",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(context, strings.error, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    compact = true,
                    accent = true
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        CvsTextField(
            value = query,
            onValueChange = { query = it },
            label = strings.searchContacts,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(strings.noContacts, color = Cvs.TextDim, fontSize = 12.sp, maxLines = 2)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.name + it.number }) { contact ->
                    ContactRow(contact)
                }
            }
        }
    }
}

@Composable
private fun ContactRow(contact: ContactEntry) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable {
                val direct = Permissions.hasCall(context)
                if (!direct) Toast.makeText(context, strings.callPermissionMissing, Toast.LENGTH_SHORT).show()
                AppLauncher.dialNumber(context, contact.number, direct)
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Cvs.Mint, Cvs.EmeraldLight))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                Format.initials(contact.name),
                color = Cvs.Black,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                contact.name,
                color = Cvs.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                contact.number,
                color = Cvs.TextDim,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF35C79A))))
                .clickable {
                    val direct = Permissions.hasCall(context)
                    AppLauncher.dialNumber(context, contact.number, direct)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Phone, strings.call, tint = Cvs.Black, modifier = Modifier.size(17.dp))
        }
    }
}


