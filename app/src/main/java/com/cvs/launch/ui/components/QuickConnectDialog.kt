package com.cvs.launch.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cvs.launch.core.HotspotManager
import com.cvs.launch.core.rememberWifiState
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import kotlinx.coroutines.*
import android.widget.Toast

@Composable
fun QuickConnectDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val wifi = rememberWifiState()
    var hotspot by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hotspot = HotspotManager.isHotspotEnabled(context)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = true)
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .glossySurface(corner = 24.dp)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.quickConnect,
                color = Cvs.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            Text(
                text = strings.quickConnectHint,
                color = Cvs.TextDim,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 18.dp)
            )

            // Wi-Fi kartı
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 16.dp)
                    .clickable { HotspotManager.openWifiSettings(context) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Wifi,
                    contentDescription = strings.wifi,
                    tint = if (wifi) Cvs.Mint else Cvs.Danger,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = strings.wifi,
                        color = Cvs.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (wifi) strings.connected else strings.disconnected,
                        color = if (wifi) Cvs.Mint else Cvs.Amber,
                        fontSize = 11.sp
                    )
                }
                Icon(
                    androidx.compose.material.icons.Icons.Filled.ChevronRight,
                    contentDescription = "open",
                    tint = Cvs.TextDim,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Hotspot kartı
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 16.dp)
                    .clickable { HotspotManager.openHotspotSettings(context) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.WifiTethering,
                    contentDescription = strings.hotspot,
                    tint = if (hotspot) Cvs.Mint else Cvs.TextDim,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = strings.hotspot,
                        color = Cvs.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (hotspot) strings.on else strings.off,
                        color = if (hotspot) Cvs.Mint else Cvs.TextDim,
                        fontSize = 11.sp
                    )
                }
                Icon(
                    androidx.compose.material.icons.Icons.Filled.ChevronRight,
                    contentDescription = "open",
                    tint = Cvs.TextDim,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                CvsButton(
                    text = strings.close,
                    onClick = onDismiss,
                    compact = true,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}