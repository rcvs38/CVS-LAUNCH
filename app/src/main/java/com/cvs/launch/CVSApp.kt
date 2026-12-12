package com.cvs.launch

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore

import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cvs.launch.core.AppLauncher
import com.cvs.launch.core.LaunchableApp
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.MediaSessionHelper
import com.cvs.launch.core.MenuTarget
import com.cvs.launch.core.SplitScreenController
import com.cvs.launch.data.AllAppsRepository
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.data.BtDeviceStore
import com.cvs.launch.data.ContactStore
import com.cvs.launch.i18n.Lang
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.i18n.Strings
import com.cvs.launch.services.FloatingControlService
import com.cvs.launch.ui.AdminLoginScreen
import com.cvs.launch.ui.AdminPanelScreen
import com.cvs.launch.ui.BluetoothScreen
import com.cvs.launch.ui.ContactsScreen
import com.cvs.launch.ui.LauncherScreen
import com.cvs.launch.ui.SettingsScreen
import com.cvs.launch.ui.components.AppPickerDialog
import com.cvs.launch.ui.components.CvsBackground
import com.cvs.launch.ui.components.NavigationAppPickerDialog
import com.cvs.launch.ui.theme.CvsTheme
import com.cvs.launch.util.HomeRole
import com.cvs.launch.util.OverlayPermission
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Home, Settings, Bluetooth, Contacts, AdminLogin, AdminPanel }

private data class PickerRequest(
    val title: String,
    val apps: List<LaunchableApp>,
    val onPick: (LaunchableApp, Boolean) -> Unit,
    val category: AllAppsRepository.FavoriteCategory = AllAppsRepository.FavoriteCategory.APPS,
    val internalTools: List<AllAppsRepository.InternalTool> = emptyList()
)

@Composable
fun CVSApp(activity: MainActivity) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    var lang by remember { mutableStateOf(Lang.from(prefs.language)) }
    val strings = remember(lang) { Strings(lang) }

    var screen by remember { mutableStateOf(Screen.Home) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var overlayEnabled by remember { mutableStateOf(prefs.overlayEnabled) }
    var adminUnlocked by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var splitTick by remember { mutableIntStateOf(0) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var permissionTick by remember { mutableIntStateOf(0) }

    val coroutineScope = remember { CoroutineScope(Dispatchers.Main) }
    val mediaHelper = remember { MediaSessionHelper(context) }

    // Toast function (defined early for use in other functions)
    val toast: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // Permission launcher (defined early)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionTick++
    }

    // Helper functions (defined before use)
    fun allApps(): List<LaunchableApp> =
        installedApps.ifEmpty { AppLauncher.installedApps(context) }

    val launchApp: (LaunchableApp, Boolean) -> Unit = { app, split ->
        val launched = AppLauncher.launchPackage(context, app.packageName, split)
        if (!launched) toast(strings.noAppFound)
        picker = null
    }

    fun titleFor(target: MenuTarget): String = when (target) {
        MenuTarget.RADIO -> strings.radio
        MenuTarget.NAVI -> strings.navi
        MenuTarget.MUSIC -> strings.music
        MenuTarget.PHONE -> strings.phone
        MenuTarget.INTERNET -> strings.internet
        MenuTarget.APPS -> strings.allApps
    }

    fun categoryFor(target: MenuTarget): AllAppsRepository.FavoriteCategory = when (target) {
        MenuTarget.RADIO -> AllAppsRepository.FavoriteCategory.RADIO
        MenuTarget.NAVI -> AllAppsRepository.FavoriteCategory.NAVI
        MenuTarget.MUSIC -> AllAppsRepository.FavoriteCategory.MUSIC
        MenuTarget.APPS -> AllAppsRepository.FavoriteCategory.APPS
        else -> AllAppsRepository.FavoriteCategory.APPS
    }

    fun internalToolsFor(target: MenuTarget): List<AllAppsRepository.InternalTool> = when (target) {
        MenuTarget.RADIO -> AllAppsRepository.getInternalTools(context, AllAppsRepository.FavoriteCategory.RADIO)
        MenuTarget.NAVI -> AllAppsRepository.getInternalTools(context, AllAppsRepository.FavoriteCategory.NAVI)
        MenuTarget.MUSIC -> AllAppsRepository.getInternalTools(context, AllAppsRepository.FavoriteCategory.MUSIC)
        else -> emptyList()
    }

    fun openFinder(target: MenuTarget) {
        val cat = categoryFor(target)
        val music = target == MenuTarget.MUSIC
        picker = PickerRequest(
            title = titleFor(target),
            // MUSIC: music favourites plus the complete app list, no app lock-in.
            apps = if (music) allApps() else AppLauncher.appsForTarget(context, target),
            onPick = launchApp,
            category = cat,
            internalTools = if (music) emptyList() else internalToolsFor(target)
        )
    }

    val onMenu: (MenuTarget) -> Unit = { target ->
        when (target) {
            MenuTarget.NAVI -> {
                // Always open NavigationAppPickerDialog for navigation
                val cat = categoryFor(target)
                picker = PickerRequest(
                    title = strings.naviAppPickerTitle,
                    apps = AppLauncher.appsForTarget(context, target),
                    onPick = { app, _ ->
                        val launched = AppLauncher.launchPackage(context, app.packageName, split = false)
                        if (!launched) toast(strings.noAppFound)
                        picker = null
                    },
                    category = cat,
                    internalTools = internalToolsFor(target)
                )
            }
            MenuTarget.APPS, MenuTarget.MUSIC -> {
                openFinder(target)
            }
            else -> {
                val launched = AppLauncher.launchTarget(context, target, split = false)
                if (!launched) {
                    openFinder(target)
                }
            }
        }
    }

    val splitPairNow: () -> Unit = {
        val primary = prefs.splitPrimaryPackage
        val secondary = prefs.splitSecondaryPackage
        val launched = SplitScreenController.splitPair(
            context = context,
            primaryPackage = primary,
            secondaryPackage = secondary,
            primaryIntent = if (primary == null) AppLauncher.naviIntent(context) else null,
            secondaryIntent = if (secondary == null) AppLauncher.musicIntent(context) else null
        )
        toast(if (launched) strings.splitPair else strings.noAppFound)
    }

    val mergeNow: () -> Unit = {
        SplitScreenController.mergeToFullscreen(context)
        toast(strings.merge)
    }

    /** Opens a dialog to select two apps for split-screen, then launches them side by side */
    fun chooseSplitAppsForSplitScreen() {
        // First app selection (left/top)
        picker = PickerRequest(
            title = "${strings.navi} · ${strings.chooseApp}",
            apps = allApps(),
            onPick = { firstApp, _ ->
                prefs.splitPrimaryPackage = firstApp.packageName
                splitTick++
                // Second app selection (right/bottom)
                picker = PickerRequest(
                    title = "${strings.music} · ${strings.chooseApp}",
                    apps = allApps(),
                    onPick = { secondApp, _ ->
                        prefs.splitSecondaryPackage = secondApp.packageName
                        splitTick++
                        picker = null
                        
                        // Launch both apps in split-screen using FLAG_ACTIVITY_LAUNCH_ADJACENT
                        val pm = context.packageManager
                        val firstIntent = pm.getLaunchIntentForPackage(firstApp.packageName)
                        val secondIntent = pm.getLaunchIntentForPackage(secondApp.packageName)
                        
                        if (firstIntent != null && secondIntent != null) {
                            val launched = SplitScreenController.launchSplitPair(context, firstIntent, secondIntent)
                            toast(if (launched) strings.splitPair else strings.noAppFound)
                        } else {
                            toast(strings.noAppFound)
                        }
                    }
                )
            },
            category = AllAppsRepository.FavoriteCategory.APPS,
            internalTools = emptyList()
        )
    }

    // Split-screen toggle: Opens app picker dialog to select two apps, then launches them in split-screen
    // Uses FLAG_ACTIVITY_LAUNCH_ADJACENT - works on ALL Android 7+ devices without accessibility service
    val toggleSplitScreen: () -> Unit = {
        chooseSplitAppsForSplitScreen()
    }

    /** Legacy method for settings screen - just saves the selection without launching */
    fun chooseSplitApps() {
        picker = PickerRequest(
            title = "${strings.navi} · ${strings.chooseApp}",
            apps = allApps(),
            onPick = { app, _ ->
                prefs.splitPrimaryPackage = app.packageName
                splitTick++
                picker = PickerRequest(
                    title = "${strings.music} · ${strings.chooseApp}",
                    apps = allApps(),
                    onPick = { second, _ ->
                        prefs.splitSecondaryPackage = second.packageName
                        splitTick++
                        picker = null
                        toast(strings.saved)
                    }
                )
            },
            category = AllAppsRepository.FavoriteCategory.APPS,
            internalTools = emptyList()
        )
    }

    fun toggleOverlay(enabled: Boolean) {
        prefs.overlayEnabled = enabled
        overlayEnabled = enabled
        if (enabled) {
            if (OverlayPermission.canDraw(context)) {
                FloatingControlService.start(context)
                FloatingControlService.hide(context)
                toast(strings.floatingBar)
            } else {
                OverlayPermission.request(context)
                toast(strings.overlayPermissionNeeded)
            }
        } else {
            FloatingControlService.stop(context)
        }
    }

    fun requestPermissions() {
        val missing = Permissions.missing(context)
        if (missing.isEmpty()) {
            permissionTick++
            toast(strings.granted)
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun fallbackToMediaSearch(query: String) {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE)
            putExtra(MediaStore.EXTRA_MEDIA_ARTIST, query)
            putExtra(android.app.SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (context.packageManager.resolveActivity(intent, 0) != null) {
            context.startActivity(intent)
        } else {
            toast(strings.noAppFound)
        }
    }

    fun playMusicFromQuery(query: String) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DATA)
                val selection = "${MediaStore.Audio.Media.TITLE} LIKE ? OR ${MediaStore.Audio.Media.ARTIST} LIKE ?"
                val selectionArgs = arrayOf("%$query%", "%$query%")
                val cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, selectionArgs, null)

                cursor?.use { c ->
                    if (c.moveToFirst()) {
                        val idIndex = c.getColumnIndex(MediaStore.Audio.Media._ID)
                        val id = c.getLong(idIndex)
                        val contentUri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(contentUri, "audio/*")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        withContext(Dispatchers.Main) {
                            try {
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                fallbackToMediaSearch(query)
                            }
                        }
                        return@launch
                    }
                }

                withContext(Dispatchers.Main) {
                    fallbackToMediaSearch(query)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    fallbackToMediaSearch(query)
                }
            }
        }
    }

    fun makeCall(contactQuery: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val contacts = ContactStore.get(context).load().contacts
            val matchedContact = contacts.find { c ->
                c.name.lowercase().contains(contactQuery.lowercase()) ||
                c.number.lowercase().contains(contactQuery.lowercase())
            }

            matchedContact?.let { contact ->
                val number = contact.number
                if (number.isNotBlank()) {
                    withContext(Dispatchers.Main) {
                        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (Permissions.hasCall(context)) {
                            context.startActivity(intent)
                        } else {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(dialIntent)
                            toast(strings.callPermissionMissing)
                        }
                    }
                }
            } ?: run {
                val digitsOnly = contactQuery.filter { it.isDigit() || it == '+' }
                if (digitsOnly.length >= 7) {
                    withContext(Dispatchers.Main) {
                        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$digitsOnly")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (Permissions.hasCall(context)) {
                            context.startActivity(intent)
                        } else {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digitsOnly")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(dialIntent)
                            toast(strings.callPermissionMissing)
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        toast(strings.noContacts)
                    }
                }
            }
        }
    }

    fun handleVoiceCommand(command: String) {
        when {
            command.startsWith("navigate:") -> {
                val destination = command.substringAfter(":")
                toast("${strings.voiceNavStarting.replace("%s", destination)}")
            }
            command.startsWith("music:") -> {
                val query = command.substringAfter(":")
                playMusicFromQuery(query)
            }
            command.startsWith("call:") -> {
                val contact = command.substringAfter(":")
                makeCall(contact)
            }
            command == "media_stop" -> {
                mediaHelper.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP))
                mediaHelper.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP))
            }
            command == "media_pause" -> {
                mediaHelper.playPause()
            }
            command == "media_resume" -> {
                mediaHelper.playPause()
            }
            command == "media_next" -> {
                mediaHelper.next()
            }
            command == "media_previous" -> {
                mediaHelper.previous()
            }
            command == "radio" -> {
                onMenu(MenuTarget.RADIO)
            }
            command == "split_screen" -> {
                toggleSplitScreen()
            }
            command == "merge_screen" -> {
                mergeNow()
            }
            command == "park" -> {
                toast(strings.voiceParkSaving)
            }
            command == "find_car" -> {
                toast(strings.voiceFindCar)
            }
            command == "settings" -> {
                screen = Screen.Settings
            }
        }
    }

    fun goBack() {
        when (screen) {
            Screen.Home -> Unit
            Screen.Settings -> screen = Screen.Home
            Screen.Bluetooth, Screen.Contacts, Screen.AdminLogin -> screen = Screen.Settings
            Screen.AdminPanel -> {
                adminUnlocked = false
                screen = Screen.Settings
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
                overlayEnabled = prefs.overlayEnabled
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { AppLauncher.installedApps(context) }
        delay(800L)
        val missing = Permissions.missing(context)
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }

    BackHandler(enabled = picker != null || screen != Screen.Home) {
        if (picker != null) picker = null else goBack()
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        CvsTheme {
            CvsBackground {
                when (screen) {
                    Screen.Home -> LauncherScreen(
                        onMenu = onMenu,
                        onSettings = { screen = Screen.Settings },
                        onSplit = toggleSplitScreen,
                        onMerge = mergeNow
                    )

                    Screen.Settings -> {
                        val pm = context.packageManager
                        fun appLabel(pkg: String?): String? = pkg?.let {
                            runCatching {
                                pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString()
                            }.getOrNull()
                        }
                        val primaryLabel = remember(splitTick) { appLabel(prefs.splitPrimaryPackage) }
                        val secondaryLabel = remember(splitTick) { appLabel(prefs.splitSecondaryPackage) }
                        val btCount = remember(screen, resumeTick) { BtDeviceStore.get(context).all().size }
                        val contactCount = remember(screen, resumeTick) {
                            ContactStore.get(context).load().contacts.size
                        }
                        val isDefault = remember(screen, resumeTick) { HomeRole.isDefault(context) }
                        val missing = remember(permissionTick, screen) {
                            Permissions.missing(context).size
                        }

                        SettingsScreen(
                            lang = lang,
                            onLanguage = { selected ->
                                lang = selected
                                prefs.language = selected.code
                            },
                            overlayEnabled = overlayEnabled,
                            onToggleOverlay = { toggleOverlay(it) },
                            onSplitPair = splitPairNow,
                            onMerge = mergeNow,
                            onChooseSplitApps = { chooseSplitApps() },
                            splitPairLabel = (primaryLabel ?: strings.navi) + "  +  " +
                                (secondaryLabel ?: strings.music),
                            bluetoothCount = btCount,
                            contactCount = contactCount,
                            onBluetooth = { screen = Screen.Bluetooth },
                            onContacts = { screen = Screen.Contacts },
                            onAdmin = { screen = Screen.AdminLogin },
                            onBack = { screen = Screen.Home },
                            isDefaultLauncher = isDefault,
                            onSetDefaultLauncher = {
                                HomeRole.requestDefault(activity)
                                toast(strings.homeRequested)
                            },
                            onRequestPermissions = { requestPermissions() },
                            missingPermissions = missing,
                            versionName = BuildConfig.VERSION_NAME,
                            repo = prefs.repo,
                            autoCarHotspot = prefs.autoCarHotspot
                        )
                    }

                    Screen.Bluetooth -> BluetoothScreen(
                        onBack = { screen = Screen.Settings },
                        onRequestPermissions = { requestPermissions() }
                    )

                    Screen.Contacts -> ContactsScreen(
                        onBack = { screen = Screen.Settings },
                        onRequestPermissions = { requestPermissions() }
                    )

                    Screen.AdminLogin -> AdminLoginScreen(
                        onBack = { screen = Screen.Settings },
                        onUnlocked = {
                            adminUnlocked = true
                            screen = Screen.AdminPanel
                        }
                    )

                    Screen.AdminPanel -> {
                        if (!adminUnlocked) {
                            LaunchedEffect(Unit) { screen = Screen.AdminLogin }
                        } else {
                            AdminPanelScreen(
                                onBack = {
                                    adminUnlocked = false
                                    screen = Screen.Settings
                                },
                                onOpenBluetooth = { screen = Screen.Bluetooth },
                                onOpenContacts = { screen = Screen.Contacts },
                                onSetDefaultLauncher = {
                                    HomeRole.requestDefault(activity)
                                    toast(strings.homeRequested)
                                },
                                onRequestPermissions = { requestPermissions() }
                            )
                        }
                    }
                }

                picker?.let { request ->
                    if (request.category == AllAppsRepository.FavoriteCategory.NAVI) {
                        NavigationAppPickerDialog(
                            title = request.title,
                            apps = request.apps,
                            onDismiss = { picker = null },
                            onPick = { app -> request.onPick(app, false) },
                            internalTools = request.internalTools
                        )
                    } else {
                        AppPickerDialog(
                            title = request.title,
                            apps = request.apps,
                            onDismiss = { picker = null },
                            onPick = { app, split -> request.onPick(app, split) },
                            category = request.category,
                            internalTools = request.internalTools
                        )
                    }
                }
            }
        }
    }
}