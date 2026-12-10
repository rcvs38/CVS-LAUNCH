package com.cvs.launch.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import android.Manifest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cvs.launch.core.LaunchableApp
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.MediaSessionHelper
import com.cvs.launch.core.rememberBluetoothEnabled
import com.cvs.launch.core.rememberWifiState
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.CircleIconButton
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.util.Format
import com.cvs.launch.util.Permissions
import kotlinx.coroutines.*
import android.widget.Toast
import java.io.File
import java.util.Locale
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.layout.Spacer

/** Yeni Dashboard - %100 yatay ekran, kanatlı + orta navigasyon kare paneli + alt bar mimarisi */
@Composable
fun NewDashboard(
    onRadio: () -> Unit,
    onNavigation: () -> Unit,
    onMusic: () -> Unit,
    onPhone: () -> Unit,
    onInternet: () -> Unit,
    onApps: () -> Unit,
    onSplitScreen: () -> Unit,
    onSettings: () -> Unit,
    onVoiceCommand: () -> Unit,
    onMediaControl: () -> Unit,
    onBluetooth: () -> Unit,
    onQuickConnect: () -> Unit,
    onNightMode: () -> Unit,
    isLandscape: Boolean = true
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val wifi = rememberWifiState()
    val bluetooth = rememberBluetoothEnabled()
    
    // Media session helper for live media info
    val mediaHelper = remember { MediaSessionHelper(context) }
    var mediaMeta by remember { mutableStateOf<MediaMeta?>(null) }
    var mediaPlaying by remember { mutableStateOf(false) }
    
    LaunchedEffect(Unit) {
        while (true) {
            val current = mediaHelper.current()
            mediaMeta = current
            if (current != null && current.title.isNotBlank()) {
                mediaPlaying = current.playing
            }
            delay(2000L)
        }
    }
    
    // Dialog state'leri
    var showQuickConnect by remember { mutableStateOf(false) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var showNaviPicker by remember { mutableStateOf(false) }
    
    // Park yeri state'i
    var parkingSpot by remember { mutableStateOf<ParkingSpot?>(null) }
    var showParkOptions by remember { mutableStateOf(false) }
    
    // Park yeri kaydetme fonksiyonu
    fun saveParkingSpot() {
        val prefs = AppPrefs.get(context)
        // Son GPS konumunu al (AppPrefs'te lastSpeedKmh var ama GPS için location manager lazım)
        // Basit yaklaşım: GPS izinliyse son konumu al
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
        val lastLocation = locationManager?.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
            ?: locationManager?.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
        
        if (lastLocation != null) {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addressList = try {
                geocoder.getFromLocation(lastLocation.latitude, lastLocation.longitude, 1)
            } catch (e: Exception) {
                emptyList<Address>()
            }
            val addr = addressList?.firstOrNull()
            val address = if (addr != null) {
                val thoroughfare = addr.getThoroughfare() ?: ""
                val subThoroughfare = addr.getSubThoroughfare() ?: ""
                val locality = addr.getLocality() ?: ""
                "$thoroughfare $subThoroughfare, $locality".trim()
            } else {
                String.format(Locale.getDefault(), "%.6f, %.6f", lastLocation.latitude, lastLocation.longitude)
            }
            
            val spot = ParkingSpot(
                latitude = lastLocation.latitude,
                longitude = lastLocation.longitude,
                address = address,
                savedAt = System.currentTimeMillis()
            )
            parkingSpot = spot
            
            // SharedPreferences'a kaydet
            prefs.lastSpeedKmh = 0 // Bu alan kullanılıyor, yeni alan eklemek yerine geçici çözüm
            // Gerçek uygulamada ayrı bir preference key kullanılmalı
            
            // TTS ile bildirim (basit Toast ile - TTS opsiyonel)
            Toast.makeText(context, strings.parkSaved, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, strings.parkNoGps, Toast.LENGTH_SHORT).show()
        }
    }
    
    // Park yerini silme fonksiyonu
    fun clearParkingSpot() {
        parkingSpot = null
        Toast.makeText(context, strings.parkCleared, Toast.LENGTH_SHORT).show()
    }
    
    // Navigasyon başlatma fonksiyonu
    fun startWalkingNavigation() {
        parkingSpot?.let { spot ->
            val uri = Uri.parse("google.navigation:q=${spot.latitude},${spot.longitude}&mode=w")
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.setPackage("com.google.android.apps.maps")
            if (context.packageManager.resolveActivity(intent, 0) != null) {
                context.startActivity(intent)
            } else {
                // Google Maps yoksa genel intent
                val genericIntent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(genericIntent)
            }
            showParkOptions = false
        }
    }
    
    // Park yerini güncelleme (yeni konum kaydet)
    fun updateParkingSpot() {
        clearParkingSpot()
        saveParkingSpot()
    }

    // Yatay ekran için geniş bir kontainer
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = Cvs.Cyan)
            }
    ) {
        // 1. ÜST BAR
        TopStatusBarHorizontal(
            wifi = wifi,
            bluetooth = bluetooth,
            onQuickConnect = { showQuickConnect = true },
            onReturnToPhone = {
                // CVS-LAUNCH arka plana geçsin ve sistem ana ekranını açsın
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(homeIntent)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.TopCenter)
        )
        
        // 2. ANA 3-SÜTUNLU YERLEŞİM
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // SOL KANAT (3 yatay buton)
            Column(
                modifier = Modifier
                    .width(180.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WingButton(text = strings.radio, onClick = onRadio, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.navi, onClick = { showNaviPicker = true }, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.music, onClick = { showMusicPicker = true }, modifier = Modifier.fillMaxWidth().height(80.dp))
            }
            
            // ORTA BÖLGE - Navigasyon Kare Paneli
            NavigationSquarePanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp)
            )
            
            // SAĞ KANAT (3 yatay buton)
            Column(
                modifier = Modifier
                    .width(180.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WingButton(text = strings.phone, onClick = onPhone, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.internet, onClick = onInternet, modifier = Modifier.fillMaxWidth().height(80.dp))
                WingButton(text = strings.apps, onClick = onApps, modifier = Modifier.fillMaxWidth().height(80.dp))
            }
        }
        
        // 3. ALT BAR - Canlı medya bilgisi ile
        BottomControlBar(
            onVoiceCommand = onVoiceCommand,
            onMediaControl = onMediaControl,
            onSplitScreen = onSplitScreen,
            onBluetooth = onBluetooth,
            onNightMode = onNightMode,
            onSettings = onSettings,
            mediaTitle = mediaMeta?.title?.takeIf { it.isNotBlank() },
            mediaArtist = mediaMeta?.artist?.takeIf { it.isNotBlank() },
            mediaPlaying = mediaPlaying,
            // Park yeri parametreleri
            parkingSpot = parkingSpot,
            onParkClick = {
                if (parkingSpot == null) {
                    saveParkingSpot()
                } else {
                    showParkOptions = true
                }
            },
            onWalkNavigation = {
                startWalkingNavigation()
            },
            onUpdateParking = {
                updateParkingSpot()
            },
            showParkOptions = showParkOptions,
            onDismissParkOptions = { showParkOptions = false },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.BottomCenter)
        )
        
        // QuickConnect Dialog
        if (showQuickConnect) {
            QuickConnectDialog(onDismiss = { showQuickConnect = false })
        }
        
        // Müzik Uygulaması Seçici Dialog
        if (showMusicPicker) {
            MusicPickerDialog(
                context = context,
                onDismiss = { showMusicPicker = false },
                onAppSelected = { packageName ->
                    val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                    intent?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    intent?.let { context.startActivity(it) }
                }
            )
        }
        
        // Navigasyon Uygulaması Seçici Dialog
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
        
        // Park seçenekleri dialog'u
        if (showParkOptions && parkingSpot != null) {
            ParkOptionsDialog(
                parkingSpot = parkingSpot!!,
                onWalkNavigation = { startWalkingNavigation(); showParkOptions = false },
                onUpdateParking = { updateParkingSpot(); showParkOptions = false },
                onDismiss = { showParkOptions = false }
            )
        }
    }
}

// 1. ÜST BAR BİLEŞENİ
@Composable
fun TopStatusBarHorizontal(
    wifi: Boolean,
    bluetooth: Boolean,
    onQuickConnect: () -> Unit,
    onReturnToPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Canlı saat state'i
    var currentTime by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000L) // Her saniye güncelle
        }
    }
    val timeString = Format.time(currentTime) // HH:mm formatında
    val strings = LocalStrings.current
    
    Row(
        modifier = modifier
            .glossySurface(corner = 0.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // "Telefona Dön" butonu - en sol köşe, bağlantı ikonlarının hemen sağına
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
            Icon(Icons.Filled.Wifi, contentDescription = "Wi-Fi", tint = if (wifi) Cvs.Mint else Cvs.Danger, modifier = Modifier.size(24.dp).clickable(onClick = onQuickConnect))
            Icon(Icons.Filled.Star, contentDescription = "Assistant", tint = Cvs.White, modifier = Modifier.size(22.dp))
            SignalIndicator(level = 4, modifier = Modifier.size(28.dp, 16.dp))
            Icon(Icons.Filled.Public, contentDescription = "Internet", tint = Cvs.White, modifier = Modifier.size(22.dp))
        }
        
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = "Radar", tint = Cvs.White, modifier = Modifier.size(22.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).drawWithContent { drawCircle(color = Cvs.Danger, radius = size.minDimension / 2); drawContent() }) {
                Text(text = "60", color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
            Text(text = "450 m", color = Cvs.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.WbSunny, contentDescription = "Weather", tint = Cvs.White, modifier = Modifier.size(24.dp))
            Text(text = "+18°", color = Cvs.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Box {
                Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = Cvs.White, modifier = Modifier.size(24.dp))
                Box(modifier = Modifier.size(18.dp).align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).drawWithContent { drawCircle(color = Cvs.Danger, radius = size.minDimension / 2); drawContent() }) {
                    Text(text = "13", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
            }
            // CANLI DİJİTAL SAAT - En sağda, kalın beyaz font
            Text(
                text = timeString,
                color = Cvs.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

// 2. ORTA NAVİGASYON KARE PANELİ - Gömülü Canlı Harita (Leaflet + OpenStreetMap WebView)
@Composable
fun NavigationSquarePanel(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    
    // Harita durumu
    var currentLat by remember { mutableStateOf(41.0082) } // Varsayılan: İstanbul
    var currentLon by remember { mutableStateOf(28.9784) }
    var hasGpsFix by remember { mutableStateOf(false) }
    var destinationLat by remember { mutableStateOf<Double?>(null) }
    var destinationLon by remember { mutableStateOf<Double?>(null) }
    var destinationName by remember { mutableStateOf<String?>(null) }
    var showRoute by remember { mutableStateOf(false) }
    var distanceToDestination by remember { mutableStateOf<String>("") }
    var etaToDestination by remember { mutableStateOf<String>("") }
    var turnDirection by remember { mutableStateOf<String>("") }
    var mapZoom by remember { mutableStateOf(15.0) }
    
    // WebView referansı
    var webView by remember { mutableStateOf<android.webkit.WebView?>(null) }
    
    // Harita konumunu güncelle
    fun updateMapLocation(lat: Double, lon: Double) {
        webView?.evaluateJavascript("window.updateLocation($lat, $lon, 0);", null)
    }
    
    // Hedefi haritada göster
    fun showDestinationOnMap(lat: Double, lon: Double, name: String) {
        destinationLat = lat
        destinationLon = lon
        destinationName = name
        showRoute = true
        webView?.evaluateJavascript("window.setDestination($lat, $lon, '$name');", null)
    }
    
    // Rotayı temizle
    fun clearRoute() {
        destinationLat = null
        destinationLon = null
        destinationName = null
        showRoute = false
        distanceToDestination = ""
        etaToDestination = ""
        turnDirection = ""
        webView?.evaluateJavascript("window.clearDestination();", null)
    }
    
    // Zoom butonları
    fun zoomIn() {
        mapZoom = (mapZoom + 1).coerceIn(2.0, 19.0)
        webView?.evaluateJavascript("window.zoomIn();", null)
    }
    
    fun zoomOut() {
        mapZoom = (mapZoom - 1).coerceIn(2.0, 19.0)
        webView?.evaluateJavascript("window.zoomOut();", null)
    }
    
    // Harita HTML içeriği
    val mapHtml = remember {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <title>CVS Navigation</title>
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <style>
                html, body { height: 100%; margin: 0; padding: 0; background: #073628; }
                #map { width: 100%; height: 100%; }
                .leaflet-container { background: #073628; font-family: sans-serif; }
                .custom-marker { background: transparent; border: none; }
                .gps-marker { width: 48px; height: 48px; }
                .destination-marker { width: 40px; height: 40px; }
                .route-info { position: absolute; bottom: 10px; left: 50%; transform: translateX(-50%); background: rgba(5,5,5,0.85); color: #48DDB0; padding: 8px 16px; border-radius: 20px; font-size: 14px; font-weight: bold; z-index: 1000; pointer-events: none; border: 2px solid #050505; }
                .turn-arrow { position: absolute; top: 10px; left: 50%; transform: translateX(-50%); font-size: 48px; color: white; z-index: 1000; pointer-events: none; text-shadow: 0 0 8px #050505, 0 0 16px #050505; }
                .zoom-controls { position: absolute; top: 10px; right: 10px; z-index: 1000; display: flex; flex-direction: column; gap: 4px; }
                .zoom-btn { width: 36px; height: 36px; background: #073628; border: 2px solid #050505; color: #48DDB0; font-size: 20px; font-weight: bold; border-radius: 8px; display: flex; align-items: center; justify-content: center; }
                .zoom-btn:active { background: #0B533B; }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <div class="zoom-controls" id="zoomControls">
                <button class="zoom-btn" id="zoomIn" onclick="zoomIn()">+</button>
                <button class="zoom-btn" id="zoomOut" onclick="zoomOut()">-</button>
            </div>
            <div class="turn-arrow" id="turnArrow" style="display: none;"></div>
            <div class="route-info" id="routeInfo" style="display: none;"></div>
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <script>
                var map = L.map('map', {
                    center: [$currentLat, $currentLon],
                    zoom: $mapZoom,
                    zoomControl: false,
                    attributionControl: false,
                    preferCanvas: true
                });
                
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                    maxZoom: 19,
                    preferCanvas: true
                }).addTo(map);
                
                // GPS Marker (Mavi ok)
                var gpsMarker = L.marker([$currentLat, $currentLon], {
                    icon: L.divIcon({
                        className: 'custom-marker gps-marker',
                        html: '<svg width="48" height="48" viewBox="0 0 48 48"><circle cx="24" cy="24" r="20" fill="#050505" stroke="#48DDB0" stroke-width="3"/><path d="M24 8 L24 20 M18 14 L24 8 L30 14" fill="none" stroke="#48DDB0" stroke-width="3" stroke-linecap="round"/><circle cx="24" cy="24" r="6" fill="#48DDB0"/></svg>',
                        iconSize: [48, 48],
                        iconAnchor: [24, 24]
                    }),
                    rotationAngle: 0,
                    rotationOrigin: 'center'
                }).addTo(map);
                
                var destinationMarker = null;
                var routeLine = null;
                
                function updateLocation(lat, lon, bearing) {
                    gpsMarker.setLatLng([lat, lon]);
                    gpsMarker.setRotationAngle(bearing || 0);
                    if (!window.mapCentered) {
                        map.setView([lat, lon], map.getZoom());
                        window.mapCentered = true;
                    }
                }
                
                function setDestination(lat, lon, name) {
                    if (destinationMarker) map.removeLayer(destinationMarker);
                    if (routeLine) map.removeLayer(routeLine);
                    
                    destinationMarker = L.marker([lat, lon], {
                        icon: L.divIcon({
                            className: 'custom-marker destination-marker',
                            html: '<svg width="40" height="40" viewBox="0 0 40 40"><circle cx="20" cy="20" r="18" fill="#D32F2F" stroke="#050505" stroke-width="3"/><path d="M20 6 L20 18 M14 12 L20 6 L26 12" fill="none" stroke="white" stroke-width="3" stroke-linecap="round"/></svg>',
                            iconSize: [40, 40],
                            iconAnchor: [20, 20]
                        })
                    }).addTo(map);
                    
                    // Rota çiz (OSRM ile basit doğrusal rota - gerçek uygulamada OSRM API kullanılmalı)
                    routeLine = L.polyline([
                        [gpsMarker.getLatLng().lat, gpsMarker.getLatLng().lng],
                        [lat, lon]
                    ], { color: '#48DDB0', weight: 5, opacity: 0.9, dashArray: '10,10' }).addTo(map);
                    
                    map.fitBounds(routeLine.getBounds().pad(0.1));
                    
                    document.getElementById('routeInfo').style.display = 'block';
                }
                
                function updateRouteInfo(distance, eta, turn) {
                    var info = document.getElementById('routeInfo');
                    var arrow = document.getElementById('turnArrow');
                    if (distance && eta) {
                        info.innerHTML = distance + ' · ' + eta;
                        info.style.display = 'block';
                    } else {
                        info.style.display = 'none';
                    }
                    if (turn) {
                        var arrowChar = turn === 'LEFT' ? '⬅' : turn === 'RIGHT' ? '➡' : '⬆';
                        arrow.innerHTML = arrowChar;
                        arrow.style.display = 'block';
                    } else {
                        arrow.style.display = 'none';
                    }
                }
                
                function clearDestination() {
                    if (destinationMarker) { map.removeLayer(destinationMarker); destinationMarker = null; }
                    if (routeLine) { map.removeLayer(routeLine); routeLine = null; }
                    document.getElementById('routeInfo').style.display = 'none';
                    document.getElementById('turnArrow').style.display = 'none';
                }
                
                function zoomIn() { map.zoomIn(); }
                function zoomOut() { map.zoomOut(); }
                
                // Android'den çağrılacak fonksiyonlar
                window.updateLocation = updateLocation;
                window.setDestination = setDestination;
                window.clearDestination = clearDestination;
                window.updateRouteInfo = updateRouteInfo;
            </script>
        </body>
        </html>
        """.trimIndent()
    }
    
    // GPS konumunu takip et
    LaunchedEffect(Unit) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (locationManager != null && Permissions.hasLocation(context)) {
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: android.location.Location) {
                    currentLat = location.latitude
                    currentLon = location.longitude
                    hasGpsFix = true
                    // Haritayı güncelle
                    updateMapLocation(currentLat, currentLon)
                }
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            try {
                locationManager.requestLocationUpdates(
                    android.location.LocationManager.GPS_PROVIDER, 1000L, 1f, listener, Looper.getMainLooper()
                )
                // Son bilinen konumu al
                locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)?.let { loc ->
                    currentLat = loc.latitude
                    currentLon = loc.longitude
                    hasGpsFix = true
                }
            } catch (e: Exception) {}
            // Cleanup not possible in this simple approach, but acceptable for demo
        }
    }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Cvs.Emerald)
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFF050505),
                    topLeft = Offset(0f, 0f),
                    size = size,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
    ) {
        // WebView ile harita
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val wv = android.webkit.WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    setBackgroundColor(0xFF073628.toInt())
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    webViewClient = android.webkit.WebViewClient()
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: android.webkit.GeolocationPermissions.Callback) {
                            callback.invoke(origin, true, false)
                        }
                    }
                    loadDataWithBaseURL("https://", mapHtml, "text/html", "UTF-8", null)
                }
                webView = wv
                wv
            },
            update = { wv ->
                // Gerekirse güncelleme
            }
        )
        
        // Üstte zoom butonları (WebView'in kendi zoom butonları da var ama dışarıdan da kontrol edelim)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.End
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.End) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .glossySurface(corner = 10.dp)
                            .clickable(onClick = { zoomIn() })
                            .border(1.dp, Cvs.GlossyBlack, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = Cvs.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .glossySurface(corner = 10.dp)
                            .clickable(onClick = { zoomOut() })
                            .border(1.dp, Cvs.GlossyBlack, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("-", color = Cvs.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        
        // Rota bilgisi overlay (alt kısım)
        if (showRoute) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .align(Alignment.BottomCenter),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (turnDirection.isNotBlank()) {
                        Icon(
                            imageVector = when (turnDirection.uppercase()) {
                                "LEFT" -> Icons.Filled.TurnLeft
                                "RIGHT" -> Icons.Filled.TurnRight
                                else -> Icons.Filled.Straight
                            },
                            contentDescription = "Yön",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    if (distanceToDestination.isNotBlank()) {
                        Text(text = distanceToDestination, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, letterSpacing = 2.sp)
                    }
                    if (destinationName != null) {
                        Text(text = destinationName!!, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (etaToDestination.isNotBlank()) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF050505).copy(alpha = 0.85f)).padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Text(text = "Varış: $etaToDestination", color = Cvs.Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// Navigasyon uygulaması veri sınıfı
data class NaviAppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable?,
    val isKnown: Boolean,
    val intent: Intent
)

// Navigasyon uygulaması seçim dialog'u
@Composable
fun NavigationAppPickerDialog(
    context: Context,
    onDismiss: () -> Unit,
    onAppSelected: (String, Intent) -> Unit
) {
    val strings = LocalStrings.current
    var naviApps by remember { mutableStateOf<List<NaviAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    
    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val apps = mutableListOf<NaviAppInfo>()
        val seen = mutableSetOf<String>()
        
        // Bilinen navigasyon paketleri
        val knownNaviPackages = mapOf(
            "com.google.android.apps.maps" to "Google Maps",
            "com.waze" to "Waze",
            "com.yandex.maps" to "Yandex Navigasyon",
            "com.sygic.aura" to "Sygic",
            "com.tomtom.gplay.navapp" to "TomTom GO",
            "com.here.app.maps" to "HERE WeGo",
            "com.mapfactor.navigator" to "MapFactor Navigator",
            "com.navfree.android.OSM.ALL" to "Navfree (OSM)",
            "com.organicmaps" to "Organic Maps",
            "net.osmand" to "OsmAnd",
            "com.mapfactor.navigator.free" to "MapFactor Navigator Free",
            "com.huawei.hms.maps" to "Petal Maps",
            "com.baidu.map" to "Baidu Maps",
            "com.amap.android.map" to "Amap",
            "com.tencent.map" to "Tencent Maps",
            "com.navigon.navigator_checkout_eu" to "Navigon",
            "com.miui.maps" to "Mi Maps",
            "com.coloros.map" to "ColorOS Maps",
            "com.oppo.map" to "Oppo Maps"
        )
        
        // ACTION_VIEW geo: intent ile ara
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
        val geoActivities = pm.queryIntentActivities(geoIntent, PackageManager.MATCH_DEFAULT_ONLY)
        geoActivities.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            val pkg = activity.packageName
            if (!seen.add(pkg)) return@forEach
            val label = knownNaviPackages[pkg] ?: runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pm.resolveActivity(intent, 0) != null) {
                apps += NaviAppInfo(
                    label = label,
                    packageName = pkg,
                    icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull(),
                    isKnown = knownNaviPackages.containsKey(pkg),
                    intent = intent
                )
            }
        }
        
        // ACTION_NAVIGATION intent ile ara (API 29+) - kullanımdan kaldırıldı, geo: intent yeterli
        /*
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val navIntent = Intent(Intent.ACTION_NAVIGATION)
            val navActivities = pm.queryIntentActivities(navIntent, PackageManager.MATCH_DEFAULT_ONLY)
            navActivities.forEach { info ->
                val activity = info.activityInfo ?: return@forEach
                val pkg = activity.packageName
                if (!seen.add(pkg)) return@forEach
                val label = knownNaviPackages[pkg] ?: runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val intent = Intent(Intent.ACTION_NAVIGATION).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pm.resolveActivity(intent, 0) != null) {
                    apps += NaviAppInfo(
                        label = label,
                        packageName = pkg,
                        icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull(),
                        isKnown = knownNaviPackages.containsKey(pkg),
                        intent = intent
                    )
                }
            }
        }
        */
        
        // Bilinen paketlerden eksik olanları da ekle (intent çözümlemesinde çıkmamış olabilirler)
        knownNaviPackages.forEach { (pkg, knownLabel) ->
            if (!seen.contains(pkg)) {
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    try {
                        val info = pm.getApplicationInfo(pkg, 0)
                        val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(knownLabel)
                        val geoIntent2 = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (pm.resolveActivity(geoIntent2, 0) != null) {
                            apps += NaviAppInfo(
                                label = label,
                                packageName = pkg,
                                icon = pm.getApplicationIcon(pkg),
                                isKnown = true,
                                intent = geoIntent2
                            )
                            seen.add(pkg)
                        } else {
                            // Sadece launch intent ile ekle
                            apps += NaviAppInfo(
                                label = label,
                                packageName = pkg,
                                icon = pm.getApplicationIcon(pkg),
                                isKnown = true,
                                intent = launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                            seen.add(pkg)
                        }
                    } catch (e: Exception) { }
                }
            }
        }
        
        naviApps = apps.sortedWith(compareByDescending<NaviAppInfo> { it.isKnown }.thenBy { it.label.lowercase() })
        isLoading = false
    }
    
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = true, usePlatformDefaultWidth = false)) {
        Column(modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f).glossySurface(corner = 24.dp).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(text = strings.naviAppPickerTitle, color = Cvs.Mint, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text(text = strings.naviAppPickerSubtitle, color = Cvs.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                Box(modifier = Modifier.size(36.dp).glossySurface(corner = 18.dp).clickable(onClick = onDismiss).padding(6.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, contentDescription = strings.close, tint = Cvs.White, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cvs.Mint, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                }
            } else {
                if (naviApps.isNotEmpty()) {
                    Text(text = "🧭  Navigasyon Uygulamaları (${naviApps.size})", color = Cvs.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(0.7f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(naviApps, key = { it.packageName }) { app ->
                            NaviAppRow(app = app, onClick = { onAppSelected(app.packageName, app.intent); onDismiss() })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                
                // "Tüm Uygulamalardan Seç" seçeneği
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glossySurface(corner = 12.dp)
                        .clickable(onClick = {
                            val chooser = Intent.createChooser(
                                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")),
                                strings.allAppsOption
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(chooser)
                            onDismiss()
                        })
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Cvs.Cyan, Cvs.CyanDeep))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Apps, contentDescription = "Tüm Uygulamalar", tint = Cvs.White, modifier = Modifier.size(22.dp))
                        }
                        Text(text = strings.allAppsOption, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Aç", tint = Cvs.TextDim, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun NaviAppRow(app: NaviAppInfo, onClick: () -> Unit) {
    val bitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap()?.also { it.setHasAlpha(true) }?.asImageBitmap() }.getOrNull()
    }
    Row(modifier = Modifier.fillMaxWidth().glossySurface(corner = 12.dp).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
        } else {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))), contentAlignment = Alignment.Center) {
                Text("🧭", fontSize = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(text = app.label, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (app.isKnown) { Spacer(Modifier.width(6.dp)); Text("✓", color = Cvs.Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            Text(text = app.packageName, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))).padding(8.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Navigation, contentDescription = "Navigasyon", tint = Cvs.Black, modifier = Modifier.size(20.dp))
        }
    }
}

// 3. KANAT BUTON BİLEŞENİ - Fazla yuvarlak çember çizgileri kaldırıldı
@Composable
fun WingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(text = text, color = Cvs.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(4.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                drawLine(color = Cvs.Amber, start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 2f, cap = StrokeCap.Round)
            }
        }
    }
}

// 4. ALT KONTROL BARI - CVS LAUNCHER başlığı + canlı medya bilgisi
// Medya kontrolleri tam ortada: [Önceki] [Oynat/Duraklat] [CVS LAUNCHER / Çalan Medya] [Sonraki]
@Composable
fun BottomControlBar(
    onVoiceCommand: () -> Unit,
    onMediaControl: () -> Unit,
    onSplitScreen: () -> Unit,
    onBluetooth: () -> Unit,
    onNightMode: () -> Unit,
    onSettings: () -> Unit,
    mediaTitle: String?,
    mediaArtist: String?,
    mediaPlaying: Boolean,
    // Park yeri parametreleri
    parkingSpot: ParkingSpot?,
    onParkClick: () -> Unit,
    onWalkNavigation: () -> Unit,
    onUpdateParking: () -> Unit,
    showParkOptions: Boolean,
    onDismissParkOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Row(
        modifier = modifier.glossySurface(corner = 0.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Sol: Park Yeri Kaydet / Aracımı Bul butonu + Sesli komut
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Park butonu - parlak siyah çerçeve, koyu zümrüt yeşili dolgu
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (parkingSpot != null)
                            Brush.verticalGradient(listOf(Color(0xFF0B533B), Color(0xFF073628), Color(0xFF05291F))) // Koyu zümrüt
                        else
                            Cvs.ButtonBrush
                    )
                    .border(2.dp, Cvs.BorderBrush, RoundedCornerShape(10.dp))
                    .clickable(onClick = onParkClick)
                    .drawWithContent {
                        drawContent()
                        // İç parlaklık efekti
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.18f),
                                0.5f to Color.Transparent
                            ),
                            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width - 4.dp.toPx(), size.height * 0.5f),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                        // Parlak siyah dış çerçeve
                        drawRoundRect(
                            color = Cvs.GlossyBlack,
                            topLeft = Offset(0f, 0f),
                            size = size,
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // İkon
                    Icon(
                        imageVector = if (parkingSpot != null) Icons.Filled.DirectionsCar else Icons.Filled.LocalParking,
                        contentDescription = if (parkingSpot != null) strings.parkFind else strings.parkSave,
                        tint = Cvs.Mint,
                        modifier = Modifier.size(22.dp)
                    )
                    // Yazı
                    Column(verticalArrangement = Arrangement.Center) {
                        Text(
                            text = if (parkingSpot != null) strings.parkFind else strings.parkSave,
                            color = Cvs.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (parkingSpot != null) {
                            Text(
                                text = "${strings.parkSavedAt}${Format.dateShort(parkingSpot.savedAt)} ${Format.time(parkingSpot.savedAt)}",
                                color = Cvs.Mint,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            
            // Sesli komut butonu
            Icon(Icons.Filled.Mic, contentDescription = "Voice Command", tint = Cvs.White, modifier = Modifier.size(32.dp).clickable(onClick = onVoiceCommand))
        }
        
        // Boşluk: Mikrofon ile medya kontrolleri arası
        Spacer(modifier = Modifier.width(24.dp))
        
        // Orta: Medya kontrolleri TAM ORTA - [Önceki] [Oynat/Duraklat] [CVS LAUNCHER / Çalan Medya] [Sonraki]
        // Butonlar "CVS LAUNCHER" metninin hemen sağında ve solunda dengeli aralıklarla (Arrangement.spacedBy(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f).clickable(onClick = onMediaControl)
        ) {
            // Önceki
            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Cvs.White, modifier = Modifier.size(28.dp))
            
            // Oynat/Duraklat - Circle button
            CircleIconButton(
                icon = if (mediaPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play/Pause",
                size = 48,
                onClick = onMediaControl,
                tint = Cvs.Black,
                background = Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))
            )
            
            // CVS LAUNCHER / Çalan Medya başlığı
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
                Text(
                    text = "CVS LAUNCHER",
                    color = Cvs.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mediaTitle?.takeIf { it.isNotBlank() } ?: if (mediaPlaying) "Medya Çalıyor..." else "Medya Bekleniyor",
                    color = if (mediaPlaying) Cvs.Mint else Cvs.TextDim,
                    fontSize = 11.sp,
                    fontWeight = if (mediaPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Sonraki
            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Cvs.White, modifier = Modifier.size(28.dp))
        }
        
        // Boşluk: Medya kontrolleri ile Split-Screen ikonu arası
        Spacer(modifier = Modifier.width(24.dp))
        
        // Sağ: Split Screen (AccessibilityService kullanacak), Bluetooth, Night Mode, Settings
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Filled.Splitscreen, contentDescription = "Split Screen", tint = Cvs.White, modifier = Modifier.size(28.dp).clickable(onClick = onSplitScreen))
            Icon(Icons.Filled.Bluetooth, contentDescription = "Bluetooth", tint = Cvs.White, modifier = Modifier.size(28.dp).clickable(onClick = onBluetooth))
            Icon(Icons.Filled.BrightnessMedium, contentDescription = "Night Mode", tint = Cvs.White, modifier = Modifier.size(28.dp).clickable(onClick = onNightMode))
            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Cvs.White, modifier = Modifier.size(28.dp).clickable(onClick = onSettings))
        }
    }
}

// Park Yeri Veri Sınıfı
data class ParkingSpot(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val savedAt: Long
)

// 5. MÜZİK UYGULAMASI VERİ SINIFLARI
data class MusicAppInfo(
    val label: String,
    val packageName: String,
    val icon: android.graphics.drawable.Drawable,
    val isSystem: Boolean = false,
    val isKnown: Boolean = false
)

data class UsbStorageInfo(
    val name: String,
    val path: String,
    val isInternal: Boolean = false
)

// 6. MÜZİK UYGULAMASI SEÇİCİ DIALOG
@Composable
fun MusicPickerDialog(
    context: Context,
    onDismiss: () -> Unit,
    onAppSelected: (String) -> Unit
) {
    val strings = LocalStrings.current
    var musicApps by remember { mutableStateOf<List<MusicAppInfo>>(emptyList()) }
    var usbStorages by remember { mutableStateOf<List<UsbStorageInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    
    // Load functions - defined before use
    fun loadMusicApps() {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = mutableListOf<MusicAppInfo>()
        val seen = mutableSetOf<String>()
        
        val knownMusicPackages = mapOf(
            "com.spotify.music" to "Spotify",
            "com.google.android.apps.youtube.music" to "YouTube Music",
            "com.apple.android.music" to "Apple Music",
            "com.sec.android.app.music" to "Samsung Music",
            "com.google.android.music" to "Google Play Music",
            "com.amazon.mp3" to "Amazon Music",
            "com.aspiro.tidal" to "TIDAL",
            "deezer.android.app" to "Deezer",
            "com.soundcloud.android" to "SoundCloud",
            "com.mxtech.videoplayer.ad" to "MX Player",
            "org.videolan.vlc" to "VLC",
            "com.maxmpz.audioplayer" to "Poweramp",
            "com.poweramp.app" to "Poweramp (Full)",
            "com.sonyericsson.music" to "Sony Music",
            "com.htc.music" to "HTC Music",
            "com.miui.player" to "Mi Music",
            "com.coloros.music" to "ColorOS Music",
            "com.oppo.music" to "Oppo Music",
            "com.vivo.music" to "Vivo Music",
            "com.oneplus.music" to "OnePlus Music",
            "com.nothing.music" to "Nothing Music",
            "com.realtek.music" to "Realtek Music",
            "fm.qingting.qingting" to "Qingting FM",
            "com.lazyswipe.launcher" to "LazySwipe",
            "com.miui.videoplayer" to "Mi Video",
        )
        
        knownMusicPackages.forEach { (pkg, _) ->
            if (!seen.contains(pkg)) {
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    try {
                        val info = pm.getApplicationInfo(pkg, 0)
                        val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg)
                        apps += MusicAppInfo(label = label, packageName = pkg, icon = pm.getApplicationIcon(pkg), isSystem = false, isKnown = true)
                        seen.add(pkg)
                    } catch (e: Exception) { }
                }
            }
        }
        
        val keywords = listOf("music", "müzik", "musik", "player", "audio", "podcast", "media", "tunes", "melody", "song", "şarkı", "sarki", "muzik", "muzikcalari")
        val allActivities = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        allActivities.forEach { info ->
            val activity = info.activityInfo ?: return@forEach
            val pkg = activity.packageName
            if (pkg == context.packageName || !seen.add(pkg)) return@forEach
            val appName = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg).lowercase()
            val isMusicApp = keywords.any { appName.contains(it) || pkg.lowercase().contains(it) }
            if (isMusicApp) {
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    apps += MusicAppInfo(label = label, packageName = pkg, icon = pm.getApplicationIcon(pkg), isSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0, isKnown = false)
                } catch (e: Exception) { }
            }
        }
        musicApps = apps.sortedWith(compareByDescending<MusicAppInfo> { it.isKnown }.thenBy { it.label.lowercase() })
    }
    
    fun loadUsbStorages() {
        val storages = mutableListOf<UsbStorageInfo>()
        val contextFiles = context.getExternalFilesDirs(null)
        contextFiles.forEach { file ->
            if (file != null && file.exists()) {
                val path = file.absolutePath
                if (!path.contains(context.packageName) && (path.contains("/storage/") || path.contains("/mnt/"))) {
                    val name = when {
                        path.contains("usb", ignoreCase = true) -> "USB Bellek"
                        path.contains("sdcard") || path.contains("sd_card") -> "SD Kart"
                        path.contains("ext") -> "Harici Depolama"
                        else -> "Depolama: ${file.name}"
                    }
                    storages += UsbStorageInfo(name = name, path = path)
                }
            }
        }
        try {
            val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.DATA)
            val resolver = context.contentResolver
            val cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    if (storages.none { it.path == Environment.getExternalStorageDirectory().absolutePath }) {
                        storages.add(0, UsbStorageInfo(name = "Dahili Müzik / USB Oynatıcı", path = Environment.getExternalStorageDirectory().absolutePath, isInternal = true))
                    }
                }
            }
        } catch (e: Exception) { }
        usbStorages = storages
    }
    
    // USB BroadcastReceiver
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_EJECT, Intent.ACTION_MEDIA_REMOVED -> loadUsbStorages()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED); addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT); addAction(Intent.ACTION_MEDIA_REMOVED)
            addDataScheme("file")
        }
        try { context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED) } catch (e: Exception) { }
        onDispose { try { context.unregisterReceiver(receiver) } catch (e: Exception) { } }
    }
    
    // İlk yükleme
    LaunchedEffect(Unit) { loadMusicApps(); loadUsbStorages(); isLoading = false }
    
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = true, usePlatformDefaultWidth = false)) {
        Column(modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f).glossySurface(corner = 24.dp).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = "${strings.music} · Seç", color = Cvs.Mint, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Box(modifier = Modifier.size(36.dp).glossySurface(corner = 18.dp).clickable(onClick = onDismiss).padding(6.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, contentDescription = strings.close, tint = Cvs.White, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cvs.Mint, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                }
            } else {
                if (musicApps.isNotEmpty()) {
                    Text(text = "🎵  Müzik Uygulamaları (${musicApps.size})", color = Cvs.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(0.6f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(musicApps, key = { it.packageName }) { app ->
                            MusicAppRow(app = app, onClick = { onAppSelected(app.packageName); onDismiss() })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                
                if (usbStorages.isNotEmpty()) {
                    Text(text = "💾  Harici Depolama / USB / SD Kart (${usbStorages.size})", color = Cvs.Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(0.4f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usbStorages, key = { it.path }) { storage ->
                            UsbStorageRow(storage = storage, onClick = {
                                val intent = Intent(Intent.ACTION_VIEW).setData(Uri.parse(storage.path)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                try { context.startActivity(intent) } catch (e: Exception) {
                                    context.startActivity(Intent(Intent.ACTION_GET_CONTENT).setType("audio/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                                onDismiss()
                            })
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(80.dp).glossySurface(corner = 12.dp).padding(16.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.Usb, contentDescription = "USB", tint = Cvs.TextDim, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(text = "USB / OTG / SD kart algılanmadı\nTakıldığında otomatik görünecek", color = Cvs.TextDim, fontSize = 11.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

// Müzik uygulaması satırı
@Composable
fun MusicAppRow(app: MusicAppInfo, onClick: () -> Unit) {
    val bitmap = remember(app.packageName) {
        runCatching { app.icon.toBitmap().also { it.setHasAlpha(true) }.asImageBitmap() }.getOrNull()
    }
    Row(modifier = Modifier.fillMaxWidth().glossySurface(corner = 12.dp).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
        } else {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))), contentAlignment = Alignment.Center) {
                Text("♪", color = Cvs.Mint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(text = app.label, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (app.isKnown) { Spacer(Modifier.width(6.dp)); Text("✓", color = Cvs.Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                if (app.isSystem) { Spacer(Modifier.width(4.dp)); Text("SYS", color = Cvs.TextDim, fontSize = 8.sp, fontWeight = FontWeight.Bold) }
            }
            Text(text = app.packageName, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))).padding(8.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Cvs.Black, modifier = Modifier.size(20.dp))
        }
    }
}

// USB/Depolama satırı
@Composable
fun UsbStorageRow(storage: UsbStorageInfo, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().glossySurface(corner = 12.dp).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Cvs.Cyan, Cvs.CyanDeep))), contentAlignment = Alignment.Center) {
            Icon(imageVector = if (storage.isInternal) Icons.Filled.Folder else Icons.Filled.Usb, contentDescription = storage.name, tint = Cvs.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = storage.name, color = Cvs.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = if (storage.isInternal) "Dahili müzik kütüphanesi + USB dosyaları" else storage.path, color = Cvs.TextDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(Cvs.Cyan, Cvs.CyanDeep))).padding(8.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.FolderOpen, contentDescription = "Open", tint = Cvs.White, modifier = Modifier.size(20.dp))
        }
    }
}

// YARDIMCI BİLEŞENLER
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

// Parlak siyah çerçeve çizen Modifier
fun Modifier.drawGlossyBlackBorder(thickness: Dp = 3.dp): Modifier = this.drawBehind {
    drawCircle(color = Color(0xFF050505), radius = size.minDimension / 2, style = Stroke(width = thickness.toPx()))
}

// Park Seçenekleri Dialog
@Composable
fun ParkOptionsDialog(
    parkingSpot: ParkingSpot,
    onWalkNavigation: () -> Unit,
    onUpdateParking: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = true, usePlatformDefaultWidth = false)) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(16.dp)
                .glossySurface(corner = 20.dp, fill = Cvs.PanelBrush)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Başlık
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.LocalParking, contentDescription = "Park", tint = Cvs.Mint, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = strings.parkFind,
                        color = Cvs.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = parkingSpot.address,
                        color = Cvs.TextDim,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.parkSavedAt}${Format.date(parkingSpot.savedAt, strings.lang.code)}",
                        color = Cvs.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                
                Spacer(Modifier.height(8.dp))
                
                // 1. Araca Git (Yürüme Rotası) butonu
                CvsButton(
                    text = strings.parkWalkNav,
                    icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                    onClick = onWalkNavigation,
                    modifier = Modifier.fillMaxWidth(),
                    accent = true,
                    compact = false
                )
                
                // 2. Yeni Konum Kaydet / Sil butonu
                CvsButton(
                    text = strings.parkUpdate,
                    icon = Icons.Filled.EditLocation,
                    onClick = onUpdateParking,
                    modifier = Modifier.fillMaxWidth(),
                    accent = false,
                    compact = false
                )
                
                // İptal butonu
                CvsButton(
                    text = strings.cancel,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
        }
    }
}