package com.cvs.launch.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Radio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.MediaSessionHelper
import com.cvs.launch.core.MenuTarget
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.DashboardButton
import com.cvs.launch.ui.components.NewDashboard
import kotlinx.coroutines.delay

@Composable
fun LauncherScreen(
    onMenu: (MenuTarget) -> Unit,
    onSettings: () -> Unit,
    onSplit: () -> Unit,
    onMerge: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val mediaHelper = remember { MediaSessionHelper(context) }
    var meta by remember { mutableStateOf<MediaMeta?>(null) }
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = mediaHelper.current()
            meta = current
            if (current != null && current.title.isNotBlank()) {
                playing = current.playing
            }
            delay(2000L)
        }
    }

    NewDashboard(
        onRadio = { onMenu(MenuTarget.RADIO) },
        onNavigation = { onMenu(MenuTarget.NAVI) },
        onMusic = { onMenu(MenuTarget.MUSIC) },
        onPhone = { onMenu(MenuTarget.PHONE) },
        onInternet = { onMenu(MenuTarget.INTERNET) },
        onApps = { onMenu(MenuTarget.APPS) },
        onSplitScreen = onSplit,
        onSettings = onSettings,
        onVoiceCommand = {
            // Sesli komut özelliği - mevcut CVSApp'teki handler'a bağlanacak
            onMenu(MenuTarget.PHONE) // Geçici olarak Phone'a yönlendir
        },
        onMediaControl = {
            // Medya kontrol - mevcut MediaSessionHelper'a bağlanacak
            mediaHelper.playPause()
            playing = !playing
        },
        onBluetooth = {
            // Bluetooth ekranına git
            onMenu(MenuTarget.PHONE) // Geçici olarak Phone (Bluetooth altında)
        },
        onQuickConnect = {
            // QuickConnectDialog - NewDashboard'ın kendi içinde gösteriliyor
        },
        onNightMode = {
            // Gece/Gündüz modu - tema değiştirme (şimdilik toast göster)
            Toast.makeText(context, "Gece/Gündüz modu yakında", Toast.LENGTH_SHORT).show()
        },
        isLandscape = true // Manifest'te sensorLandscape ayarlandı
    )
}

@Composable
private fun MenuColumn(
    modifier: Modifier,
    wide: Boolean,
    onMenu: (MenuTarget) -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 6.dp)
    ) {
        DashboardButton(strings.radio, Icons.Filled.Radio, { onMenu(MenuTarget.RADIO) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
        DashboardButton(strings.navi, Icons.Filled.Navigation, { onMenu(MenuTarget.NAVI) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
        DashboardButton(strings.music, Icons.Filled.MusicNote, { onMenu(MenuTarget.MUSIC) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
    }
}

@Composable
private fun MenuColumnRight(
    modifier: Modifier,
    wide: Boolean,
    onMenu: (MenuTarget) -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 6.dp)
    ) {
        DashboardButton(strings.phone, Icons.Filled.Phone, { onMenu(MenuTarget.PHONE) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
        DashboardButton(strings.internet, Icons.Filled.Language, { onMenu(MenuTarget.INTERNET) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
        DashboardButton(strings.apps, Icons.Filled.Apps, { onMenu(MenuTarget.APPS) }, Modifier.weight(1f).fillMaxWidth(), compact = false, horizontal = true)
    }
}
