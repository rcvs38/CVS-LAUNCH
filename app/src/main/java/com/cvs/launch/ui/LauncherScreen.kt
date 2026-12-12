package com.cvs.launch.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.DashboardButton
import com.cvs.launch.ui.components.HorizontalDashboard
import com.cvs.launch.ui.theme.Cvs
import kotlinx.coroutines.delay

@Composable
fun LauncherScreen(
    onMenu: (MenuTarget) -> Unit,
    onSettings: () -> Unit,
    onSplit: () -> Unit,
    onSplitLongPress: () -> Unit,
    onMerge: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val mediaHelper = remember { MediaSessionHelper(context) }
    var meta by remember { mutableStateOf<MediaMeta?>(null) }
    var playing by remember { mutableStateOf(false) }
    val prefs = remember { AppPrefs.get(context) }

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

    // Use the new Horizontal Dashboard layout
    HorizontalDashboard(
        onRadio = { onMenu(MenuTarget.RADIO) },
        onNavigation = { onMenu(MenuTarget.NAVI) },
        onMusic = { onMenu(MenuTarget.MUSIC) },
        onPhone = { onMenu(MenuTarget.PHONE) },
        onInternet = { onMenu(MenuTarget.INTERNET) },
        onApps = { onMenu(MenuTarget.APPS) },
        onSplitScreen = onSplit,
        onSplitScreenLongPress = onSplitLongPress,
        onSettings = onSettings,
        onReturnToPhone = {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(homeIntent)
        }
    )
}

// Keep MenuColumn for other uses (Settings screen, etc.)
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
        DashboardButton(strings.radio, Icons.Filled.Radio, { onMenu(MenuTarget.RADIO) }, Modifier, compact = false, horizontal = true)
        DashboardButton(strings.navi, Icons.Filled.Navigation, { onMenu(MenuTarget.NAVI) }, Modifier, compact = false, horizontal = true)
        DashboardButton(strings.music, Icons.Filled.MusicNote, { onMenu(MenuTarget.MUSIC) }, Modifier, compact = false, horizontal = true)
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
        DashboardButton(strings.phone, Icons.Filled.Phone, { onMenu(MenuTarget.PHONE) }, Modifier, compact = false, horizontal = true)
        DashboardButton(strings.internet, Icons.Filled.Language, { onMenu(MenuTarget.INTERNET) }, Modifier, compact = false, horizontal = true)
        DashboardButton(strings.apps, Icons.Filled.Apps, { onMenu(MenuTarget.APPS) }, Modifier, compact = false, horizontal = true)
    }
}