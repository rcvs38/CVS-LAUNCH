package com.cvs.launch.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface

@Composable
fun CarLogoBadge(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val strings = LocalStrings.current

    var showPicker by remember { mutableStateOf(false) }

    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(it, takeFlags)
            prefs.carLogoUri = it.toString()
            prefs.carLogoFolderUri = null
        }
    }

    val pickFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(it, takeFlags)
            prefs.carLogoFolderUri = it.toString()
            prefs.carLogoUri = null
        }
    }

    val logoBitmap = remember(prefs.carLogoUri, prefs.carLogoFolderUri) {
        if (prefs.carLogoUri != null && prefs.carLogoUri != "none") {
            try {
                val uri = Uri.parse(prefs.carLogoUri!!)
                val inputStream = context.contentResolver.openInputStream(uri)
                inputStream?.use { android.graphics.BitmapFactory.decodeStream(it) }
            } catch (e: Exception) { null }
        } else { null }
    }

    Box(
        modifier = modifier
            .glossySurface(corner = 12.dp)
            .clickable(onClick = { showPicker = true })
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (logoBitmap != null) Color.Transparent else Cvs.EmeraldDark)
            ) {
                if (logoBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = logoBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else if (prefs.carLogoFolderUri != null) {
                    Icon(Icons.Filled.FolderOpen, null, tint = Cvs.Mint, modifier = Modifier.size(16.dp).align(Alignment.Center))
                } else {
                    Icon(Icons.Filled.Star, null, tint = Cvs.Mint, modifier = Modifier.size(16.dp).align(Alignment.Center))
                }
            }
            Text(text = "CVS LAUNCHER", color = Cvs.White, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black, letterSpacing = 1.sp)
        }
    }

    if (showPicker) {
        CarLogoPickerDialog(
            onDismiss = { showPicker = false },
            onPickFromGallery = { pickImageLauncher.launch(arrayOf("image/*")) },
            onPickFolder = { pickFolderLauncher.launch(null) },
            onUseDefault = { prefs.carLogoUri = null; prefs.carLogoFolderUri = null },
            onUseNone = { prefs.carLogoUri = "none"; prefs.carLogoFolderUri = null }
        )
    }
}

@Composable
private fun CarLogoPickerDialog(
    onDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onPickFolder: () -> Unit,
    onUseDefault: () -> Unit,
    onUseNone: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = true)
    ) {
        Column(modifier = Modifier.fillMaxWidth(0.9f).glossySurface(corner = 22.dp).padding(20.dp)) {
            Text(text = strings.selectCarLogo, color = Cvs.Mint, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            Text(text = strings.searchLogos, color = Cvs.TextDim, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = strings.carLogo, color = Cvs.White, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(text = when {
                    prefs.carLogoUri == "none" -> strings.noLogo
                    prefs.carLogoUri != null -> strings.logoSelected
                    prefs.carLogoFolderUri != null -> strings.logoFolderSelected
                    else -> strings.defaultLogo
                }, color = Cvs.Mint, fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
            LogoOption(Icons.Filled.FolderOpen, strings.carLogoFolder, strings.selectLogoFolderPrompt, prefs.carLogoFolderUri != null, onPickFolder)
            Spacer(Modifier.height(8.dp))
            LogoOption(Icons.Filled.Image, strings.pickFromGallery, strings.searchLogos, prefs.carLogoUri != null && prefs.carLogoUri != "none", onPickFromGallery)
            Spacer(Modifier.height(8.dp))
            LogoOption(Icons.Filled.Star, strings.defaultLogo, "CVS varsayılan amblemi", prefs.carLogoUri == null && prefs.carLogoFolderUri == null, onUseDefault)
            Spacer(Modifier.height(8.dp))
            LogoOption(Icons.Filled.Close, strings.noLogo, "Amblem göstermeme", prefs.carLogoUri == "none", onUseNone)
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(text = strings.cancel, color = Cvs.TextDim, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun LogoOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().glossySurface(corner = 12.dp, fill = if (selected) androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Cvs.Mint.copy(alpha = 0.2f), Cvs.EmeraldDark)) else Cvs.ButtonBrush).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0))) else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark)))) {
            Icon(icon, null, tint = if (selected) Cvs.Black else Cvs.Mint, modifier = Modifier.size(22.dp).align(Alignment.Center))
        }
        Column(Modifier.weight(1f)) {
            Text(text = title, color = Cvs.White, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text(text = subtitle, color = Cvs.TextDim, fontSize = 11.sp, maxLines = 1)
        }
        if (selected) { Icon(Icons.Filled.Check, null, tint = Cvs.Mint, modifier = Modifier.size(24.dp)) }
    }
}