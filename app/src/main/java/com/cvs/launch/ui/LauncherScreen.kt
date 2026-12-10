package com.cvs.launch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import com.cvs.launch.core.AppLauncher
import com.cvs.launch.core.MediaMeta
import com.cvs.launch.core.MediaSessionHelper
import com.cvs.launch.core.MenuTarget
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.DashboardButton
import com.cvs.launch.ui.components.MediaBar
import com.cvs.launch.ui.components.SpeedGauge
import com.cvs.launch.ui.components.TopStatusBar
import com.cvs.launch.ui.components.rememberGpsState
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
    val gps = rememberGpsState(enabled = true)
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val wide = maxWidth > 620.dp || maxWidth > maxHeight
        val buttonHeight = if (wide) 0.dp else 70.dp

        Column(Modifier.fillMaxSize()) {
            TopStatusBar(compact = !wide)
            Spacer(Modifier.height(if (wide) 8.dp else 10.dp))

            if (wide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MenuColumn(
                        modifier = Modifier.weight(0.24f).fillMaxHeight(),
                        wide = true,
                        onMenu = onMenu
                    )
                    SpeedGauge(
                        gps = gps,
                        modifier = Modifier.weight(0.52f).fillMaxHeight(),
                        onClick = { onMenu(MenuTarget.NAVI) }
                    )
                    MenuColumnRight(
                        modifier = Modifier.weight(0.24f).fillMaxHeight(),
                        wide = true,
                        onMenu = onMenu
                    )
                }
            } else {
                SpeedGauge(
                    gps = gps,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    onClick = { onMenu(MenuTarget.NAVI) }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardButton(strings.radio, Icons.Filled.Radio, { onMenu(MenuTarget.RADIO) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                    DashboardButton(strings.navi, Icons.Filled.Navigation, { onMenu(MenuTarget.NAVI) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                    DashboardButton(strings.music, Icons.Filled.MusicNote, { onMenu(MenuTarget.MUSIC) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardButton(strings.phone, Icons.Filled.Phone, { onMenu(MenuTarget.PHONE) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                    DashboardButton(strings.internet, Icons.Filled.Language, { onMenu(MenuTarget.INTERNET) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                    DashboardButton(strings.apps, Icons.Filled.Apps, { onMenu(MenuTarget.APPS) }, Modifier.weight(1f).height(buttonHeight), compact = true)
                }
            }

            Spacer(Modifier.height(if (wide) 8.dp else 10.dp))
            MediaBar(
                meta = meta,
                playing = playing,
                onPrevious = { mediaHelper.previous() },
                onPlayPause = {
                    mediaHelper.playPause()
                    playing = !playing
                },
                onNext = { mediaHelper.next() },
                onSplit = onSplit,
                onMerge = onMerge,
                onSettings = onSettings,
                compact = !wide
            )
        }
    }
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
