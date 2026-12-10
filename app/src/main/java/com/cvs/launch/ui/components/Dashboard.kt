package com.cvs.launch.ui.components

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Looper
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.WeatherData
import com.cvs.launch.core.WeatherRepository
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.util.Format
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class GpsState(val speedKmh: Int, val bearing: Float, val hasFix: Boolean)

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
        val receiver = object : BroadcastReceiver() {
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
fun rememberWifiState(): Boolean {
    val context = LocalContext.current
    var connected by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        fun update() {
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
        update()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { update() }
            override fun onLost(network: Network) { update() }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { update() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return connected
}

@Composable
fun rememberBluetoothEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        fun read() {
            enabled = runCatching {
                val adapter = BluetoothAdapter.getDefaultAdapter()
                adapter?.isEnabled == true
            }.getOrDefault(false)
        }
        read()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) = read()
        }
        runCatching {
            context.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return enabled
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
            val (lat, lon) = coords ?: (41.0082 to 28.9784) // Istanbul fallback
            data = WeatherRepository.fetch(lat, lon) ?: data
            delay(15 * 60 * 1000L)
        }
    }
    return data
}

fun weatherIcon(code: Int?): ImageVector = when (code) {
    0 -> Icons.Filled.WbSunny
    1, 2 -> Icons.Filled.WbSunny
    3 -> Icons.Filled.Cloud
    45, 48 -> Icons.Filled.Grain
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Filled.Grain
    71, 73, 75, 77, 85, 86 -> Icons.Filled.AcUnit
    95, 96, 99 -> Icons.Filled.FlashOn
    else -> Icons.Filled.Cloud
}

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
            Icon(Icons.Filled.Wifi, null, tint = if (wifi) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(15.dp))
            Text(
                text = "$battery%",
                color = Cvs.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.weight(1f))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = Format.time(now),
                color = Cvs.Black,
                fontSize = if (compact) 20.sp else 26.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            Text(
                text = dateLabel(now, strings.lang.code),
                color = Cvs.Emerald,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier
                .glossySurface(corner = 14.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = weatherIcon(weather?.code),
                contentDescription = strings.weather,
                tint = Cvs.Amber,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = weather?.let { Format.temperature(it.tempC) } ?: "--°",
                    color = Cvs.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = strings.weatherText(weather?.code),
                    color = Cvs.TextDim,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun onlyCompact(compact: Boolean, a: Dp, b: Dp): Dp = if (compact) a else b

private fun dateLabel(now: Long, lang: String): String {
    val locale = if (lang == "de") Locale.GERMAN else Locale("tr", "TR")
    return java.text.SimpleDateFormat("dd MMM EEE", locale).format(java.util.Date(now)).uppercase(locale)
}

@Composable
fun SpeedGauge(
    gps: GpsState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val maxSpeed = 180f
    val targetSweep = (gps.speedKmh.coerceIn(0, 180) / maxSpeed) * 270f
    val sweep by animateFloatAsState(targetValue = targetSweep, animationSpec = tween(550), label = "gauge")
    val pulse by rememberInfiniteTransition(label = "gpsPulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "pulse"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val minDimension = min(maxWidth.value, maxHeight.value)
        val speedFont = with(LocalDensity.current) { (minDimension * 0.27f).toSp() }
        val unitFont = with(LocalDensity.current) { (minDimension * 0.062f).toSp() }

        Canvas(Modifier.fillMaxSize()) {
            val diameter = min(size.width, size.height)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val rim = diameter * 0.045f

            // outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Cvs.Mint.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // glossy black rim
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF000000), Color(0xFF39423F), Color(0xFF000000)),
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius)
                ),
                radius = radius - rim / 2,
                center = center
            )
            drawCircle(
                color = Cvs.GlossyBlack,
                radius = radius - rim,
                center = center
            )

            // emerald dial face
            val faceRadius = radius - rim * 2.1f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Cvs.EmeraldLight, Cvs.Emerald, Cvs.EmeraldDark),
                    center = Offset(center.x - faceRadius * 0.3f, center.y - faceRadius * 0.35f),
                    radius = faceRadius * 1.7f
                ),
                radius = faceRadius,
                center = center
            )

            // tick marks, 270 degree sweep from 135 to 405
            for (i in 0..36) {
                val angle = 135f + i * 7.5f
                val rad = Math.toRadians(angle.toDouble())
                val major = i % 6 == 0
                val inner = faceRadius * if (major) 0.80f else 0.855f
                val outer = faceRadius * 0.94f
                val start = Offset(
                    center.x + (cos(rad) * inner).toFloat(),
                    center.y + (sin(rad) * inner).toFloat()
                )
                val end = Offset(
                    center.x + (cos(rad) * outer).toFloat(),
                    center.y + (sin(rad) * outer).toFloat()
                )
                drawLine(
                    color = if (major) Cvs.Mint else Cvs.MintDim.copy(alpha = 0.45f),
                    start = start,
                    end = end,
                    strokeWidth = if (major) 3.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // scale labels
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.parseColor("#9DFFE0")
                alpha = 200
                textSize = diameter * 0.036f
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(
                    "sans-serif-condensed",
                    android.graphics.Typeface.BOLD
                )
            }
            listOf(90 to "90").forEach { (value, text) ->
                val angle = 135f + (value / 180f) * 270f
                val rad = Math.toRadians(angle.toDouble())
                val labelRadius = faceRadius * 0.70f
                val x = center.x + (cos(rad) * labelRadius).toFloat()
                val y = center.y + (sin(rad) * labelRadius).toFloat()
                drawContext.canvas.nativeCanvas.drawText(
                    text,
                    x,
                    y + labelPaint.textSize * 0.35f,
                    labelPaint
                )
            }

            // progress arc
            val arcRadius = faceRadius * 0.985f
            drawArc(
                color = Cvs.Mint.copy(alpha = 0.15f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(width = diameter * 0.018f, cap = StrokeCap.Round)
            )
            if (sweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Cvs.Mint,
                        0.65f to Color(0xFF5DF7C3),
                        1f to Cvs.Cyan
                    ),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2, arcRadius * 2),
                    style = Stroke(width = diameter * 0.018f, cap = StrokeCap.Round)
                )
            }

            // top gloss
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(center.x - faceRadius * 0.3f, center.y - faceRadius * 0.42f),
                    radius = faceRadius * 0.9f
                ),
                radius = faceRadius,
                center = center
            )

            // inner hairline
            drawCircle(
                color = Color.Black.copy(alpha = 0.65f),
                radius = faceRadius * 0.66f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = Format.speed(gps.speedKmh),
                    color = Cvs.White,
                    fontSize = speedFont,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = speedFont
                )
            }
            Text(
                text = strings.speedUnit,
                color = Cvs.Mint,
                fontSize = unitFont,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Navigation,
                    contentDescription = strings.heading,
                    tint = Cvs.Mint,
                    modifier = Modifier
                        .size(14.dp)
                        .rotate(gps.bearing)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${Format.bearingDirection(gps.bearing)} · ${gps.bearing.toInt()}°",
                    color = Cvs.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (gps.hasFix) Cvs.Mint.copy(alpha = 1f)
                            else Cvs.Amber.copy(alpha = pulse)
                        )
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (gps.hasFix) strings.gpsReady else strings.gpsSearching,
                    color = if (gps.hasFix) Cvs.Mint else Cvs.Amber,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
fun DashboardButton(
    label: String,
    icon: ImageVector,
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
        Row(
            modifier = base.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Cvs.Mint.copy(alpha = 0.24f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = Cvs.Mint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = Cvs.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    Column(
        modifier = base.padding(horizontal = 6.dp, vertical = if (compact) 8.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 42.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Cvs.Mint.copy(alpha = 0.24f), Color.Transparent)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = Cvs.Mint,
                modifier = Modifier.size(if (compact) 23.dp else 28.dp)
            )
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Text(
            text = label,
            color = Cvs.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 9.sp else 11.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MediaLabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    compact: Boolean
) {
    Column(
        modifier = Modifier
            .glossySurface(corner = 10.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = Cvs.Mint, modifier = Modifier.size(if (compact) 15.dp else 18.dp))
        Text(
            text = label,
            color = Cvs.TextDim,
            fontSize = if (compact) 6.sp else 7.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            letterSpacing = 0.3.sp
        )
    }
}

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WideActionButton(Icons.Filled.CallSplit, strings.split, onSplit, Modifier.weight(1f))
                WideActionButton(Icons.Filled.FullscreenExit, strings.merge, onMerge, Modifier.weight(1f))
                WideActionButton(Icons.Filled.Settings, strings.settings, onSettings, Modifier.weight(1f))
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glossySurface(corner = 18.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MediaArtwork(compact = false)
        Spacer(Modifier.width(10.dp))
        MediaTexts(meta, compact = false, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        MediaTransport(playing, onPrevious, onPlayPause, onNext, compact = false)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .width(1.dp)
                .height(36.dp)
                .background(Cvs.Black.copy(alpha = 0.6f))
        )
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MediaLabelButton(Icons.Filled.CallSplit, strings.split, onSplit, compact = false)
            MediaLabelButton(Icons.Filled.FullscreenExit, strings.merge, onMerge, compact = false)
            MediaLabelButton(Icons.Filled.Settings, strings.settings, onSettings, compact = false)
        }
    }
}

@Composable
private fun MediaInfoPanel(
    meta: MediaMeta?,
    playing: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 18.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MediaArtwork(compact = compact)
        Spacer(Modifier.width(7.dp))
        MediaTexts(meta, compact = compact, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        MediaTransport(playing, onPrevious, onPlayPause, onNext, compact = compact)
    }
}

@Composable
private fun MediaArtwork(compact: Boolean) {
    Box(
        modifier = Modifier
            .size(if (compact) 38.dp else 48.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Cvs.Mint.copy(alpha = 0.25f), Cvs.EmeraldDark))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.MusicNote,
            null,
            tint = Cvs.Mint,
            modifier = Modifier.size(if (compact) 20.dp else 26.dp)
        )
    }
}

@Composable
private fun MediaTexts(meta: MediaMeta?, compact: Boolean, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Column(modifier) {
        Text(
            text = meta?.title?.takeIf { it.isNotBlank() } ?: strings.noMedia,
            color = Cvs.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 12.sp else 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = meta?.artist?.takeIf { it.isNotBlank() }
                ?: if (meta != null) strings.nowPlaying else "Bluetooth · USB · AUX",
            color = Cvs.TextDim,
            fontSize = if (compact) 9.sp else 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MediaTransport(
    playing: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean
) {
    val strings = LocalStrings.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        CircleIconButton(Icons.Filled.SkipPrevious, strings.previous, if (compact) 30 else 36, onPrevious)
        CircleIconButton(
            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            strings.playPause,
            if (compact) 36 else 42,
            onPlayPause,
            tint = Cvs.Black,
            background = Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))
        )
        CircleIconButton(Icons.Filled.SkipNext, strings.next, if (compact) 30 else 36, onNext)
    }
}

@Composable
private fun WideActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .glossySurface(corner = 12.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = Cvs.Mint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = Cvs.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            letterSpacing = 0.3.sp
        )
    }
}
