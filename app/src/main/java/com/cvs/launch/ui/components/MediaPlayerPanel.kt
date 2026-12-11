package com.cvs.launch.ui.components

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Media item data class for the player */
data class MediaItem(
    val uri: Uri,
    val title: String,
    val isVideo: Boolean
)

/**
 * Media Player Panel - Center square component for Music + Video playback
 * Uses standard Android MediaPlayer + VideoView (no extra libraries)
 * Sources: Phone Files (ACTION_OPEN_DOCUMENT) + USB/OTG (ACTION_OPEN_DOCUMENT_TREE)
 */
@Composable
fun MediaPlayerPanel(
    modifier: Modifier = Modifier,
    onToggleFullscreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val prefs = remember { AppPrefs.get(context) }

    // State for media playback
    var mediaItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var currentIndex by remember { mutableStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableStateOf(0) }
    var duration by remember { mutableStateOf(0) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Playback control functions (defined early for launcher access)
    var playCurrent: (() -> Unit)? = null
    var playNext: (() -> Unit)? = null
    var playPrevious: (() -> Unit)? = null

    playNext = {
        if (mediaItems.isNotEmpty()) {
            currentIndex = (currentIndex + 1) % mediaItems.size
            playCurrent?.invoke()
        }
    }

    playPrevious = {
        if (mediaItems.isNotEmpty()) {
            currentIndex = (currentIndex - 1 + mediaItems.size) % mediaItems.size
            playCurrent?.invoke()
        }
    }

    playCurrent = {
        if (mediaItems.isNotEmpty()) {
            val item = mediaItems[currentIndex]
            isVideo = item.isVideo
            errorMessage = null
            
            // Release previous players
            mediaPlayer?.apply {
                stop()
                release()
            }
            mediaPlayer = null
            videoView?.apply {
                stopPlayback()
            }
            
            if (item.isVideo) {
                // Video will be played via AndroidView
                isPlaying = true
            } else {
                // Audio via MediaPlayer
                val player = MediaPlayer().apply {
                    setAudioStreamType(android.media.AudioManager.STREAM_MUSIC)
                    try {
                        setDataSource(context, item.uri)
                        prepareAsync()
                        setOnPreparedListener { mp ->
                            mp.start()
                            isPlaying = true
                            duration = mp.duration
                        }
                        setOnCompletionListener {
                            playNext?.invoke()
                        }
                        setOnErrorListener { _, _, _ ->
                            errorMessage = strings.error
                            isPlaying = false
                            true
                        }
                    } catch (e: Exception) {
                        errorMessage = "${strings.error}: ${e.message}"
                        isPlaying = false
                    }
                }
                mediaPlayer = player
            }
        }
    }

    fun playPause() {
        if (isVideo) {
            videoView?.let { vv ->
                if (isPlaying) vv.pause() else vv.start()
                isPlaying = !isPlaying
            }
        } else {
            mediaPlayer?.let { mp ->
                if (isPlaying) mp.pause() else mp.start()
                isPlaying = !isPlaying
            }
        }
    }

    fun seekTo(pos: Int) {
        if (isVideo) {
            videoView?.seekTo(pos)
        } else {
            mediaPlayer?.seekTo(pos)
        }
    }

    // Load media from URIs (phone files)
    fun loadMediaFromUris(uris: List<Uri>) {
        val items = mutableListOf<MediaItem>()
        for (uri in uris) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val isVid = mime.startsWith("video/")
            val title = getFileName(uri) ?: "Media ${items.size + 1}"
            items.add(MediaItem(uri, title, isVid))
        }
        mediaItems = items
        if (items.isNotEmpty()) {
            currentIndex = 0
            playCurrent?.invoke()
        }
    }

    // Load media from folder (USB/OTG)
    fun loadMediaFromFolder(folderUri: Uri) {
        val items = mutableListOf<MediaItem>()
        try {
            val documents = context.contentResolver.query(
                folderUri,
                null,
                null,
                null,
                null
            )
            documents?.use { cursor ->
                while (cursor.moveToNext()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val idIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    
                    val name = cursor.getString(nameIdx) ?: ""
                    val mime = cursor.getString(mimeIdx) ?: ""
                    val id = cursor.getString(idIdx) ?: ""
                    
                    if (mime.startsWith("audio/") || mime.startsWith("video/")) {
                        val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(folderUri, id)
                        val isVid = mime.startsWith("video/")
                        items.add(MediaItem(childUri, name, isVid))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MediaPlayerPanel", "Error loading folder: ${e.message}")
        }
        mediaItems = items
        if (items.isNotEmpty()) {
            currentIndex = 0
            playCurrent?.invoke()
        }
    }

    // Launchers for file picking (defined after functions so they can call them)
    val pickMultipleMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            loadMediaFromUris(uris.toList())
        }
    }

    val pickFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            // Persist permission
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            prefs.carLogoFolderUri = uri.toString()
            loadMediaFromFolder(uri)
        }
    }

    // Update position for progress bar
    LaunchedEffect(Unit) {
        while (true) {
            if (isPlaying) {
                if (isVideo) {
                    videoView?.let { vv ->
                        currentPosition = vv.currentPosition
                        if (duration == 0) duration = vv.duration
                    }
                } else {
                    mediaPlayer?.let { mp ->
                        currentPosition = mp.currentPosition
                        if (duration == 0) duration = mp.duration
                    }
                }
            }
            delay(200)
        }
    }

    // Cleanup on dispose
    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.apply {
                stop()
                release()
            }
            videoView?.stopPlayback()
        }
    }

    // VideoView via AndroidView
    val videoViewFactory = remember { VideoView(context) }
    DisposableEffect(mediaItems, currentIndex) {
        if (isVideo && mediaItems.isNotEmpty()) {
            videoViewFactory.setVideoURI(mediaItems[currentIndex].uri)
            videoViewFactory.setOnPreparedListener { mp ->
                mp.start()
                isPlaying = true
                duration = mp.duration
            }
            videoViewFactory.setOnCompletionListener { playNext?.invoke() }
            videoViewFactory.setOnErrorListener { _, _, _ ->
                errorMessage = strings.error
                isPlaying = false
                true
            }
            videoView = videoViewFactory
        }
        onDispose {
            videoViewFactory.setOnPreparedListener(null)
            videoViewFactory.setOnCompletionListener(null)
            videoViewFactory.setOnErrorListener(null)
        }
    }

    // UI
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Cvs.Black)
    ) {
        // Video surface or album art background
        if (isVideo && mediaItems.isNotEmpty()) {
            AndroidView(
                factory = { videoViewFactory },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Show logo or album art when not playing video
            CenterLogoDisplay(modifier = Modifier.fillMaxSize())
        }

        // Bottom controls bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Media title
            if (mediaItems.isNotEmpty()) {
                Text(
                    text = mediaItems[currentIndex].title,
                    color = Cvs.White,
                    fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            // Progress bar
            if (duration > 0) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Cvs.EmeraldDark)
                            .clip(RoundedCornerShape(2.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .width((currentPosition.toFloat() / duration * 100).coerceIn(0f, 100f).dp)
                                .fillMaxHeight()
                                .background(Cvs.Mint)
                                .clip(RoundedCornerShape(2.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val width = this.size.width
                                        val ratio = (offset.x / width).coerceIn(0f, 1f)
                                        seekTo((duration * ratio).toInt())
                                    }
                                }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(Format.mediaDuration(currentPosition.toLong()), color = Cvs.TextDim, fontSize = 10.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        Text(Format.mediaDuration(duration.toLong()), color = Cvs.TextDim, fontSize = 10.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }
                }
            }

            // Control buttons: Previous, Play/Pause, Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                
                // Previous
                IconButton(
                    onClick = { playPrevious?.invoke() },
                    icon = Icons.Filled.SkipPrevious,
                    size = 48.dp,
                    tint = Cvs.White
                )
                
                // Play/Pause
                IconButton(
                    onClick = { playPause() },
                    icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    size = 56.dp,
                    tint = Cvs.Black,
                    background = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))
                )
                
                // Next
                IconButton(
                    onClick = { playNext?.invoke() },
                    icon = Icons.Filled.SkipNext,
                    size = 48.dp,
                    tint = Cvs.White
                )
                
                Spacer(Modifier.weight(1f))
            }

            // Source picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton(
                    text = strings.phoneFiles,
                    icon = Icons.Filled.FilePresent,
                    onClick = {
                        pickMultipleMediaLauncher.launch(arrayOf("audio/*", "video/*"))
                    }
                )
                ActionButton(
                    text = strings.usbOtg,
                    icon = Icons.Filled.Usb,
                    onClick = {
                        pickFolderLauncher.launch(null)
                    }
                )
            }

            // Error message
            errorMessage?.let {
                Text(text = it, color = Cvs.Danger, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CenterLogoDisplay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    
    val logoBitmap = remember(prefs.carLogoUri) {
        prefs.carLogoUri?.let { uriString ->
            if (uriString != "none") {
                try {
                    val uri = Uri.parse(uriString)
                    val inputStream = context.contentResolver.openInputStream(uri)
                    inputStream?.use { it ->
                        android.graphics.BitmapFactory.decodeStream(it)
                    }
                } catch (e: Exception) {
                    null
                }
            } else null
        }
    }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Cvs.Black),
        contentAlignment = Alignment.Center
    ) {
        if (logoBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = logoBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(200.dp)
                    .graphicsLayer { alpha = 0.30f }
            )
        } else {
            // Fallback to vector drawable
            androidx.compose.foundation.Image(
                painter = painterResource(id = com.cvs.launch.R.drawable.car_logo_default),
                contentDescription = null,
                modifier = Modifier
                    .size(200.dp)
                    .graphicsLayer { alpha = 0.30f }
            )
        }
    }
}

@Composable
private fun IconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    size: androidx.compose.ui.unit.Dp,
    tint: androidx.compose.ui.graphics.Color,
    background: androidx.compose.ui.graphics.Brush? = null
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background ?: Cvs.ButtonBrush)
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun RowScope.ActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Cvs.Mint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = Cvs.White,
            fontSize = 12.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
        )
    }
}

private fun getFileName(uri: Uri): String? {
    return try {
        uri.lastPathSegment?.let { name ->
            if (name.contains(".")) name.substringBeforeLast(".") else name
        }
    } catch (e: Exception) {
        null
    }
}