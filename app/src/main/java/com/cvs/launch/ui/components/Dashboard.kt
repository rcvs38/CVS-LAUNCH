package com.cvs.launch.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EditLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.MediaSessionHelper
import com.cvs.launch.core.WeatherData
import com.cvs.launch.core.WeatherRepository
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.core.rememberWifiState
import com.cvs.launch.core.rememberBluetoothEnabled
import com.cvs.launch.util.Format
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.runCatching
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class GpsState(val speedKmh: Int, val bearing: Float, val hasFix: Boolean)

data class NaviAppInfo(
    val label: String,
    val packageName: String,
    val intent: Intent,
    val icon: android.graphics.drawable.Drawable
)

@Composable
fun rememberClock(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    return now
}

@Composable
fun rememberGpsState(enabled: Boolean): GpsState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(GpsState(0, 0f, false)) }
    DisposableEffect(enabled) {
        if (!enabled || !Permissions.has(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val speed = if (location.hasSpeed()) (location.speed * 3.6f).toInt().coerceIn(0, 400) else 0
                state = GpsState(
                    speedKmh = speed,
                    bearing = if (location.hasBearing()) location.bearing else 0f,
                    hasFix = true
                )
            }
            @Deprecated("Deprecated in API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        val attached = runCatching {
            if (manager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 1000L, 1f, listener, Looper.getMainLooper()
                )
                manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { location ->
                    val speed = if (location.hasSpeed()) (location.speed * 3.6f).toInt().coerceIn(0, 400) else 0
                    state = GpsState(speed, if (location.hasBearing()) location.bearing else 0f, true)
                }
            }
            true
        }.getOrDefault(false)
        onDispose {
            if (attached) runCatching { manager?.removeUpdates(listener) }
        }
    }
    return state
}

@Composable
fun rememberBatteryLevel(): Int {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(100) }
    DisposableEffect(Unit) {
        val receiver: BroadcastReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val value = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (value >= 0 && scale > 0) level = value * 100 / scale
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val value = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (value >= 0 && scale > 0) level = value * 100 / scale
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return level
}

@Composable
fun rememberWeather(enabled: Boolean): WeatherData? {
    val context = LocalContext.current
    var data by remember { mutableStateOf<WeatherData?>(null) }
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            val coords = runCatching {
                if (Permissions.hasLocation(context)) {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    val loc = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    if (loc != null) loc.latitude to loc.longitude else null
                } else null
            }.getOrNull()
            val (lat, lon) = coords ?: (41.0082 to 28.9784)
            data = WeatherRepository.fetch(lat, lon) ?: data
            delay(15 * 60 * 1000L)
        }
    }
    return data
}

fun weatherIcon(code: Int?): androidx.compose.ui.graphics.vector.ImageVector = when (code) {
    0 -> Icons.Filled.WbSunny
    1, 2 -> Icons.Filled.WbSunny
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.Grain
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77, 85, 86 -> Icons.Filled.AcUnit
    95, 96, 99 -> Icons.Filled.FlashOn
    else -> Icons.Filled.Cloud
}

/**
 * Horizontal Dashboard Layout - Wing buttons on sides, Center Panel in middle, Bottom Bar
 * Restores the NewDashboard architecture with:
 * - Open turquoise background (#38E4F2)
 * - Dark emerald (#0B533B) panels
 * - Bright black frames
 */
@Composable
fun HorizontalDashboard(
    onRadio: () -> Unit,
    onNavigation: () -> Unit,
    onMusic: () -> Unit,
    onPhone: () -> Unit,
    onInternet: () -> Unit,
    onApps: () -> Unit,
    onSplitScreen: () -> Unit,
    onSplitScreenLongPress: () -> Unit,
    onSettings: () -> Unit,
    onReturnToPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val wifi = rememberWifiState()
    val bluetooth = rememberBluetoothEnabled()
    val now = rememberClock()
    val battery = rememberBatteryLevel()
    val gps = rememberGpsState(true)

    // Centre media playback (phone files + USB/OTG, no external player)
    val mediaController = remember { MediaPlaybackController(context, prefs) }
    DisposableEffect(Unit) {
        onDispose { mediaController.release() }
    }

    // Quick connect dialog
    var showQuickConnect by remember { mutableStateOf(false) }
    // Navigation app picker dialog
    var showNaviPicker by remember { mutableStateOf(false) }
    // Music source picker (phone files / USB / app)
    var showMusicMenu by remember { mutableStateOf(false) }

    // ---------------------------------------------------------- media pickers
    fun loadUsbTree(treeUri: String, autoPlay: Boolean) {
        scope.launch {
            val scanned = withContext(Dispatchers.IO) {
                runCatching { MediaLibrary.scanTree(context, Uri.parse(treeUri)) }.getOrNull()
            }
            if (scanned == null) {
                prefs.usbTreeUri = null
                Toast.makeText(context, strings.usbReselect, Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (scanned.isEmpty()) {
                Toast.makeText(context, strings.usbNoMedia, Toast.LENGTH_SHORT).show()
                return@launch
            }
            mediaController.setQueue(scanned, autoPlay = autoPlay)
        }
    }

    val usbTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            prefs.usbTreeUri = uri.toString()
            loadUsbTree(uri.toString(), autoPlay = true)
        }
    }

    val phoneFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val items = MediaLibrary.itemsFromUris(context, uris)
            if (items.isEmpty()) {
                Toast.makeText(context, strings.usbNoMedia, Toast.LENGTH_SHORT).show()
            } else {
                mediaController.setQueue(items, autoPlay = true)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val requestLocation = {
        if (!Permissions.hasLocation(context)) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // Re-load the persisted USB folder once, without asking again.
    LaunchedEffect(Unit) {
        val saved = prefs.usbTreeUri
        if (!saved.isNullOrBlank()) {
            val scanned = withContext(Dispatchers.IO) {
                runCatching { MediaLibrary.scanTree(context, Uri.parse(saved)) }.getOrNull()
            }
            if (!scanned.isNullOrEmpty()) {
                mediaController.setQueue(scanned, autoPlay = false)
            }
        }
    }

    fun launchExternalApp(packageName: String, webUrl: String) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            mediaController.pausePlayback()
            runCatching {
                context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } else {
            mediaController.showWeb(webUrl, strings.webFallbackNote, appPackage = packageName)
        }
    }

    fun openUsbFolder() {
        val saved = prefs.usbTreeUri
        if (saved.isNullOrBlank()) usbTreeLauncher.launch(null)
        else loadUsbTree(saved, autoPlay = true)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Cvs.Cyan)
    ) {
        // 1. TOP STATUS BAR
        TopStatusBarHorizontal(
            wifi = wifi,
            bluetooth = bluetooth,
            battery = battery,
            now = now,
            gps = gps,
            onQuickConnect = { showQuickConnect = true },
            onReturnToPhone = onReturnToPhone,
            onRequestLocation = requestLocation,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.TopCenter)
        )

        // 2. MAIN 3-COLUMN LAYOUT
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp, bottom = 76.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // LEFT WING (3 buttons stacked vertically)
            Column(
                modifier = Modifier
                    .width(180.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WingButton(text = strings.radio, onClick = onRadio, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.wingNavi, onClick = { showNaviPicker = true }, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.music, onClick = { showMusicMenu = true }, modifier = Modifier.fillMaxWidth().height(80.dp))
            }

            // CENTER PANEL - Media player (audio + video, no ACTION_VIEW)
            CenterPanel(
                controller = mediaController,
                onChangeUsbFolder = { usbTreeLauncher.launch(null) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp)
            )

            // RIGHT WING (3 buttons stacked vertically)
            Column(
                modifier = Modifier
                    .width(180.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WingButton(text = strings.phone, onClick = onPhone, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.internet, onClick = onInternet, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.wingApps, onClick = onApps, modifier = Modifier.fillMaxWidth().height(80.dp))
            }
        }

        // 3. BOTTOM BAR
        BottomBar(
            onPhoneFiles = { phoneFilesLauncher.launch(arrayOf("audio/*", "video/*")) },
            onUsb = { openUsbFolder() },
            onUsbLongPress = { usbTreeLauncher.launch(null) },
            onYouTube = { mediaController.openYouTube() },
            onNetflix = {
                launchExternalApp("com.netflix.mediaclient", "https://www.netflix.com")
            },
            onSplitScreen = onSplitScreen,
            onSplitScreenLongPress = onSplitScreenLongPress,
            onSettings = onSettings,
            onRequestLocation = requestLocation,
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .align(Alignment.BottomCenter)
        )

        // QuickConnect Dialog
        if (showQuickConnect) {
            QuickConnectDialog(onDismiss = { showQuickConnect = false })
        }

        // Navigation App Picker Dialog
        if (showNaviPicker) {
            NavigationAppPickerDialog(
                context = context,
                onDismiss = { showNaviPicker = false },
                onAppSelected = { packageName, intent ->
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            )
        }

        // Music source picker: phone files, USB/OTG or an installed app
        if (showMusicMenu) {
            MusicSourceDialog(
                onDismiss = { showMusicMenu = false },
                onPhoneFiles = {
                    showMusicMenu = false
                    phoneFilesLauncher.launch(arrayOf("audio/*", "video/*"))
                },
                onUsb = {
                    showMusicMenu = false
                    openUsbFolder()
                },
                onChooseApp = {
                    showMusicMenu = false
                    onMusic()
                }
            )
        }
    }
}

@Composable
private fun MusicSourceDialog(
    onDismiss: () -> Unit,
    onPhoneFiles: () -> Unit,
    onUsb: () -> Unit,
    onChooseApp: () -> Unit
) {
    val strings = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.selectMediaSource,
                color = Cvs.Mint,
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MusicSourceOption(Icons.Filled.FolderOpen, strings.phoneFiles, onPhoneFiles)
                MusicSourceOption(Icons.Filled.Usb, strings.usbOtg, onUsb)
                MusicSourceOption(Icons.Filled.Apps, strings.chooseApp, onChooseApp)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = strings.cancel, color = Cvs.TextDim)
            }
        }
    )
}

@Composable
private fun MusicSourceOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Cvs.Mint, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            color = Cvs.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// 1. TOP STATUS BAR HORIZONTAL
@Composable
fun TopStatusBarHorizontal(
    wifi: Boolean,
    bluetooth: Boolean,
    battery: Int,
    now: Long,
    gps: GpsState,
    onQuickConnect: () -> Unit,
    onReturnToPhone: () -> Unit,
    onRequestLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    Row(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(Cvs.EmeraldLight, Cvs.Emerald, Cvs.EmeraldDark),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f)
                )
            )
            .border(2.dp, Cvs.BorderBrush, RoundedCornerShape(0.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // LEFT: Return to Phone + Connectivity
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .glossySurface(corner = 10.dp)
                    .clickable(onClick = onReturnToPhone)
                    .border(2.dp, Cvs.GlossyBlack, RoundedCornerShape(10.dp))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Home, contentDescription = strings.returnToPhone, tint = Cvs.White, modifier = Modifier.size(24.dp))
            }
            Icon(Icons.Filled.Wifi, contentDescription = strings.wifi, tint = if (wifi) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(24.dp).clickable(onClick = onQuickConnect))
            Icon(Icons.Filled.Bluetooth, contentDescription = strings.bluetooth, tint = if (bluetooth) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(24.dp))
            SignalIndicator(level = 4, modifier = Modifier.size(28.dp, 16.dp))
            Icon(Icons.Filled.Public, contentDescription = strings.internet, tint = Cvs.White, modifier = Modifier.size(22.dp))
        }

        // CENTER: real GPS speed (no fake values, 0 km/h without a fix)
        Row(
            modifier = Modifier
                .glossySurface(corner = 10.dp)
                .clickable(onClick = onRequestLocation)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = strings.speedUnit,
                tint = if (gps.hasFix) Cvs.Mint else Cvs.TextDim,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "${if (gps.hasFix) gps.speedKmh else 0} ${strings.speedUnit}",
                color = Cvs.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.5.sp
            )
        }

        // RIGHT: Notifications + LIVE DIGITAL CLOCK
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                Icon(Icons.Filled.Notifications, contentDescription = strings.notifications, tint = Cvs.White, modifier = Modifier.size(24.dp))
                Box(modifier = Modifier.size(18.dp).align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).drawWithContent { drawCircle(color = Cvs.Danger, radius = size.minDimension / 2); drawContent() }) {
                    Text(text = "13", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
            }
            // LIVE DIGITAL CLOCK - Bold white monospace
            Text(
                text = Format.time(now),
                color = Cvs.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
            Text(
                text = Format.battery(battery),
                color = Cvs.Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

// Signal indicator bars
@Composable
fun SignalIndicator(level: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        val density = LocalDensity.current
        val spacingPx = density.run { 2.dp.toPx() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barWidth = size.width / 7
            val maxHeight = size.height
            for (i in 0..4) {
                val barHeight = maxHeight * (i + 1) / 5
                val isActive = i < level
                drawRect(color = if (isActive) Cvs.Mint else Color.Gray.copy(alpha = 0.3f), topLeft = Offset(i * (barWidth + spacingPx), maxHeight - barHeight), size = Size(barWidth - 2, barHeight))
            }
        }
    }
}

// WING BUTTON - Large horizontal buttons for left/right wings
@Composable
fun WingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glossySurface(corner = 18.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Cvs.Mint.copy(alpha = 0.24f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Icon based on text
                when (text.uppercase()) {
                    "RADYO", "RADIO" -> Icon(Icons.Filled.Radio, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    "NAVİGASYON", "NAVIGATION", "NAVİ", "NAVI" -> Icon(Icons.Filled.Navigation, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    "MÜZİK", "MUSIK", "MUSIC" -> Icon(Icons.Filled.MusicNote, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    "TELEFON" -> Icon(Icons.Filled.Phone, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    "İNTERNET", "INTERNET" -> Icon(Icons.Filled.Language, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    "UYGULAMALAR", "APPS" -> Icon(Icons.Filled.Apps, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                    else -> Icon(Icons.Filled.Star, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp))
                }
            }
            Text(
                text = text,
                color = Cvs.White,
                fontWeight = FontWeight.Black,
                fontSize = 19.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

// 2. CENTER PANEL - Media player (audio + video, no ACTION_VIEW)
@Composable
fun CenterPanel(
    controller: MediaPlaybackController,
    onChangeUsbFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    MediaPlayerPanel(
        controller = controller,
        onChangeUsbFolder = onChangeUsbFolder,
        modifier = modifier.fillMaxSize()
    )
}

// 3. BOTTOM BAR - Park · Files · YouTube · CVS LAUNCHER + logo · USB · Ekran Böl · Netflix · Settings
@Composable
fun BottomBar(
    onPhoneFiles: () -> Unit,
    onUsb: () -> Unit,
    onUsbLongPress: () -> Unit,
    onYouTube: () -> Unit,
    onNetflix: () -> Unit,
    onSplitScreen: () -> Unit,
    onSplitScreenLongPress: () -> Unit,
    onSettings: () -> Unit,
    onRequestLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var showLogoPicker by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(Cvs.EmeraldLight, Cvs.Emerald, Cvs.EmeraldDark),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f)
                )
            )
            .border(2.dp, Cvs.BorderBrush, RoundedCornerShape(0.dp))
            .padding(horizontal = 10.dp)
    ) {
        val tight = maxWidth < 660.dp
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 6.dp)
        ) {
            ParkButton(onRequestLocation = onRequestLocation, tight = tight)
            BottomBarAction(
                icon = Icons.Filled.FilePresent,
                label = strings.filesShort,
                onClick = onPhoneFiles,
                tight = tight
            )
            BottomBarAction(
                icon = Icons.Filled.SmartDisplay,
                label = strings.youtube,
                onClick = onYouTube,
                tight = tight
            )

            // Center: exactly ONE "CVS LAUNCHER" label + active logo badge
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .clickable { showLogoPicker = true }
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (tight) 6.dp else 8.dp)
                ) {
                    Text(
                        text = "CVS LAUNCHER",
                        color = Cvs.White,
                        fontSize = if (tight) 11.sp else 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (tight) 0.4.sp else 1.0.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    CarLogoBadge(onClick = { showLogoPicker = true })
                }
            }

            BottomBarAction(
                icon = Icons.Filled.Usb,
                label = strings.usbShort,
                onClick = onUsb,
                tight = tight,
                onLongClick = onUsbLongPress
            )
            // Ekran Böl button - compact, next to USB
            BottomBarAction(
                icon = Icons.Filled.CallSplit,
                label = strings.splitScreenShort,
                onClick = onSplitScreen,
                tight = tight,
                onLongClick = onSplitScreenLongPress
            )
            BottomBarAction(
                icon = Icons.Filled.LocalMovies,
                label = strings.netflix,
                onClick = onNetflix,
                tight = tight
            )
            Box(
                modifier = Modifier
                    .size(if (tight) 38.dp else 42.dp)
                    .glossySurface(corner = 10.dp)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = strings.settings,
                    tint = Cvs.White,
                    modifier = Modifier.size(if (tight) 19.dp else 22.dp)
                )
            }
        }
    }

    if (showLogoPicker) {
        CarLogoSelectorDialog(onDismiss = { showLogoPicker = false })
    }
}

@Composable
private fun BottomBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tight: Boolean,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .height(if (tight) 54.dp else 58.dp)
            .widthIn(min = if (tight) 42.dp else 48.dp)
            .glossySurface(corner = 12.dp)
            .pointerInput(onClick, onLongClick) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick?.invoke() }
                )
            }
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Cvs.Mint,
            modifier = Modifier.size(if (tight) 18.dp else 20.dp)
        )
        Text(
            text = label,
            color = Cvs.White,
            fontSize = if (tight) 7.5.sp else 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun ParkButton(
    onRequestLocation: () -> Unit,
    tight: Boolean
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val prefs = remember { AppPrefs.get(context) }
    var showMenu by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }

    fun saveSpot() {
        if (!Permissions.hasLocation(context)) {
            onRequestLocation()
            Toast.makeText(context, strings.parkNoPermission, Toast.LENGTH_SHORT).show()
            return
        }
        val location = lastKnownLocation(context)
        if (location == null) {
            Toast.makeText(context, strings.parkNoGps, Toast.LENGTH_SHORT).show()
            return
        }
        prefs.parkLat = String.format(Locale.US, "%.6f", location.latitude)
        prefs.parkLng = String.format(Locale.US, "%.6f", location.longitude)
        prefs.parkTime = System.currentTimeMillis()
        revision++
        Toast.makeText(context, strings.parkSaved, Toast.LENGTH_SHORT).show()
    }

    val hasSpot = remember(revision) { prefs.hasParkSpot }

    BottomBarAction(
        icon = Icons.Filled.EditLocation,
        label = if (hasSpot) strings.parkFindShort else strings.parkSave,
        onClick = {
            if (!Permissions.hasLocation(context)) {
                onRequestLocation()
                Toast.makeText(context, strings.parkNoPermission, Toast.LENGTH_SHORT).show()
            } else if (prefs.hasParkSpot) {
                showMenu = true
            } else {
                saveSpot()
            }
        },
        tight = tight
    )

    if (showMenu) {
        AlertDialog(
            onDismissRequest = { showMenu = false },
            title = { Text(text = strings.parkTitle, color = Cvs.Mint, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${prefs.parkLat}, ${prefs.parkLng}",
                        color = Cvs.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.parkSavedAt + Format.date(prefs.parkTime, strings.lang.code),
                        color = Cvs.TextDim,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showMenu = false
                    if (!openParkNavigation(context, prefs)) {
                        Toast.makeText(context, strings.noNavigationApp, Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(text = strings.parkGo, color = Cvs.Mint, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        saveSpot()
                        if (prefs.hasParkSpot) showMenu = false
                    }) {
                        Text(text = strings.parkUpdate, color = Cvs.TextDim, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        prefs.clearParkSpot()
                        revision++
                        showMenu = false
                        Toast.makeText(context, strings.parkCleared, Toast.LENGTH_SHORT).show()
                    }) {
                        Text(text = strings.parkDelete, color = Cvs.Danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}

private fun lastKnownLocation(context: Context): Location? {
    if (!Permissions.hasLocation(context)) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    return providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
}

private fun openParkNavigation(context: Context, prefs: AppPrefs): Boolean {
    val lat = prefs.parkLat ?: return false
    val lng = prefs.parkLng ?: return false
    val navigation = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("google.navigation:q=$lat,$lng&mode=w")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (context.packageManager.resolveActivity(navigation, 0) != null) {
        val started = runCatching { context.startActivity(navigation) }.isSuccess
        if (started) return true
    }
    val geo = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("geo:$lat,$lng?q=$lat,$lng")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(geo) }.isSuccess
}

// Keep existing TopStatusBar for non-horizontal layouts (Settings, etc.)
@Composable
fun TopStatusBar(
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val now = rememberClock()
    val battery = rememberBatteryLevel()
    val wifi = rememberWifiState()
    val bt = rememberBluetoothEnabled()
    val weather = rememberWeather(true)

    var showQuickConnect by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .glossySurface(corner = 14.dp)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(onlyCompact(compact, 6.dp, 9.dp))
        ) {
            Icon(Icons.Filled.Bluetooth, null, tint = if (bt) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(15.dp))
            Icon(Icons.Filled.Wifi, null, tint = if (wifi) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(15.dp).clickable { showQuickConnect = true })
            Text(text = "$battery%", color = Cvs.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }

        if (showQuickConnect) {
            QuickConnectDialog(onDismiss = { showQuickConnect = false })
        }

        Spacer(Modifier.weight(1f))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = Format.time(now), color = Cvs.Black, fontSize = if (compact) 20.sp else 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
            Text(text = dateLabel(now, strings.lang.code), color = Cvs.Emerald, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
        }

        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier
                .glossySurface(corner = 14.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(imageVector = weatherIcon(weather?.code), contentDescription = strings.weather, tint = Cvs.Amber, modifier = Modifier.size(18.dp))
            Column {
                Text(text = weather?.let { Format.temperature(it.tempC) } ?: "--°", color = Cvs.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(text = strings.weatherText(weather?.code), color = Cvs.TextDim, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun onlyCompact(compact: Boolean, a: Dp, b: Dp): Dp = if (compact) a else b

private fun dateLabel(now: Long, lang: String): String {
    val locale = if (lang == "de") Locale.GERMAN else Locale("tr", "TR")
    return java.text.SimpleDateFormat("dd MMM EEE", locale).format(java.util.Date(now)).uppercase(locale)
}

// DashboardButton - keep for other screens
@Composable
fun DashboardButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    horizontal: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")

    val base = modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .glossySurface(corner = 18.dp)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)

    if (horizontal) {
        Row(modifier = base.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Cvs.Mint.copy(alpha = 0.24f), Color.Transparent))), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Cvs.Mint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(text = label, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }

    Column(modifier = base.padding(horizontal = 6.dp, vertical = if (compact) 8.dp else 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(modifier = Modifier.size(if (compact) 34.dp else 42.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Cvs.Mint.copy(alpha = 0.24f), Color.Transparent))), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = Cvs.Mint, modifier = Modifier.size(if (compact) 23.dp else 28.dp))
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Text(text = label, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = if (compact) 9.sp else 11.sp, letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// MediaBar - keep for compatibility
@Composable
fun MediaBar(
    meta: MediaMeta?,
    playing: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSplit: () -> Unit,
    onMerge: () -> Unit,
    onSettings: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    if (compact) {
        Column(modifier = modifier.fillMaxWidth()) {
            MediaInfoPanel(meta, playing, onPrevious, onPlayPause, onNext, compact = true)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WideActionButton(Icons.Filled.CallSplit, strings.split, onSplit, Modifier.weight(1f))
                WideActionButton(Icons.Filled.FullscreenExit, strings.merge, onMerge, Modifier.weight(1f))
                WideActionButton(Icons.Filled.Settings, strings.settings, onSettings, Modifier.weight(1f))
            }
        }
        return
    }

    Row(modifier = modifier.fillMaxWidth().glossySurface(corner = 18.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        MediaArtwork(compact = false)
        Spacer(Modifier.width(10.dp))
        MediaTexts(meta, compact = false, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        MediaTransport(playing, onPrevious, onPlayPause, onNext, compact = false)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(1.dp).height(36.dp).background(Cvs.Black.copy(alpha = 0.6f)))
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MediaLabelButton(Icons.Filled.CallSplit, strings.split, onSplit, compact = false)
            MediaLabelButton(Icons.Filled.FullscreenExit, strings.merge, onMerge, compact = false)
            MediaLabelButton(Icons.Filled.Settings, strings.settings, onSettings, compact = false)
        }
    }
}

@Composable
private fun MediaInfoPanel(meta: MediaMeta?, playing: Boolean, onPrevious: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit, compact: Boolean) {
    val strings = LocalStrings.current
    Row(modifier = Modifier.fillMaxWidth().glossySurface(corner = 18.dp).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        MediaArtwork(compact = compact)
        Spacer(Modifier.width(7.dp))
        MediaTexts(meta, compact = compact, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        MediaTransport(playing, onPrevious, onPlayPause, onNext, compact = compact)
    }
}

@Composable
private fun MediaArtwork(compact: Boolean) {
    Box(modifier = Modifier.size(if (compact) 38.dp else 48.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Cvs.Mint.copy(alpha = 0.25f), Cvs.EmeraldDark))), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.MusicNote, null, tint = Cvs.Mint, modifier = Modifier.size(if (compact) 20.dp else 26.dp))
    }
}

@Composable
private fun MediaTexts(meta: MediaMeta?, compact: Boolean, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Column(modifier) {
        Text(text = meta?.title?.takeIf { it.isNotBlank() } ?: strings.noMedia, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = meta?.artist?.takeIf { it.isNotBlank() } ?: if (meta != null) strings.nowPlaying else "Bluetooth · USB · AUX", color = Cvs.TextDim, fontSize = if (compact) 9.sp else 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MediaTransport(playing: Boolean, onPrevious: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit, compact: Boolean) {
    val strings = LocalStrings.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
        CircleIconButton(Icons.Filled.SkipPrevious, strings.previous, if (compact) 30 else 36, onPrevious)
        CircleIconButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, strings.playPause, if (compact) 36 else 42, onPlayPause, tint = Cvs.Black, background = Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0))))
        CircleIconButton(Icons.Filled.SkipNext, strings.next, if (compact) 30 else 36, onNext)
    }
}

@Composable
private fun WideActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.glossySurface(corner = 12.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label, tint = Cvs.Mint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = Cvs.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, letterSpacing = 0.3.sp)
    }
}

@Composable
private fun MediaLabelButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, compact: Boolean) {
    Column(modifier = Modifier.glossySurface(corner = 10.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).padding(horizontal = if (compact) 6.dp else 9.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = Cvs.Mint, modifier = Modifier.size(if (compact) 15.dp else 18.dp))
        Text(text = label, color = Cvs.TextDim, fontSize = if (compact) 6.sp else 7.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, letterSpacing = 0.3.sp)
    }
}

// 4. NAVIGATION APP PICKER DIALOG (from old NewDashboard.kt)
@Composable
fun NavigationAppPickerDialog(
    context: Context,
    onDismiss: () -> Unit,
    onAppSelected: (String, Intent) -> Unit
) {
    val strings = LocalStrings.current
    var naviApps by remember { mutableStateOf<List<NaviAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    fun loadNavigationApps() {
        val pm = context.packageManager
        val apps = mutableListOf<NaviAppInfo>()
        val seen = mutableSetOf<String>()

        // Known navigation packages with their navigation intent actions
        val knownNaviPackages = listOf(
            "com.google.android.apps.maps" to Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=")),
            "com.tomtom.gplay.navapp" to Intent(Intent.ACTION_VIEW).setPackage("com.tomtom.gplay.navapp"),
            "com.sygic.aura" to Intent(Intent.ACTION_VIEW).setPackage("com.sygic.aura"),
            "com.here.wego" to Intent(Intent.ACTION_VIEW).setPackage("com.here.wego"),
            "com.waze" to Intent(Intent.ACTION_VIEW, Uri.parse("waze://")),
            "org.osmdroid" to Intent(Intent.ACTION_VIEW).setPackage("org.osmdroid"),
            "com.navigon.navigator_free" to Intent(Intent.ACTION_VIEW).setPackage("com.navigon.navigator_free"),
            "com.navigon.mfd" to Intent(Intent.ACTION_VIEW).setPackage("com.navigon.mfd"),
            "com.tyre.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.tyre.navigator"),
            "com.miui.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.miui.navigator"),
            "com.huawei.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.huawei.navigator"),
            "com.oppo.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.oppo.navigator"),
            "com.vivo.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.vivo.navigator"),
            "com.oneplus.navigator" to Intent(Intent.ACTION_VIEW).setPackage("com.oneplus.navigator"),
        )

        // First check known navigation apps
        knownNaviPackages.forEach { (pkg, baseIntent) ->
            if (!seen.contains(pkg)) {
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(appInfo).toString()
                    val icon = pm.getApplicationIcon(pkg)
                    // Create a navigation intent
                    val navIntent = Intent(baseIntent).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    apps += NaviAppInfo(label = label, packageName = pkg, intent = navIntent, icon = icon)
                    seen.add(pkg)
                } catch (e: Exception) { }
            }
        }

        // Also search for apps with navigation-related keywords
        val keywords = listOf("navi", "navigation", "maps", "map", "gps", "route", "rota", "yol", "harita", "navigator")
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val allActivities = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        allActivities.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            val pkg = activity.packageName
            if (pkg == context.packageName || !seen.add(pkg)) return@forEach
            val appName = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg).lowercase()
            val isNaviApp = keywords.any { appName.contains(it) || pkg.lowercase().contains(it) }
            if (isNaviApp) {
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    val icon = pm.getApplicationIcon(pkg)
                    val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_MAIN).setPackage(pkg).addCategory(Intent.CATEGORY_LAUNCHER)
                    apps += NaviAppInfo(label = label, packageName = pkg, intent = launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), icon = icon)
                } catch (e: Exception) { }
            }
        }

        naviApps = apps.sortedBy { it.label.lowercase() }
        isLoading = false
    }

    // First load
    LaunchedEffect(Unit) { loadNavigationApps() }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true, usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .glossySurface(corner = 22.dp)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.navi.uppercase(),
                    color = Cvs.Mint,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                CircleIconButton(Icons.Filled.Close, strings.close, 34, onDismiss)
            }
            Spacer(Modifier.height(16.dp))

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(color = Cvs.Mint, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                }
            } else if (naviApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Navigation, contentDescription = strings.navi, tint = Cvs.TextDim, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(text = strings.noLaunchableApps, color = Cvs.TextDim, fontSize = 13.sp)
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(naviApps, key = { it.packageName }) { app ->
                        NaviAppRow(app = app, onClick = { onAppSelected(app.packageName, app.intent); onDismiss() })
                    }
                }
            }
        }
    }
}

@Composable
fun NaviAppRow(app: NaviAppInfo, onClick: () -> Unit) {
    val bitmap = remember(app.packageName) {
        runCatching { app.icon.toBitmap().also { it.setHasAlpha(true) }.asImageBitmap() }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
        } else {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))), contentAlignment = Alignment.Center) {
                Text("🧭", fontSize = 20.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = app.label, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = app.packageName, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0))))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Navigation, contentDescription = "Navigate", tint = Cvs.Black, modifier = Modifier.size(20.dp))
        }
    }
}