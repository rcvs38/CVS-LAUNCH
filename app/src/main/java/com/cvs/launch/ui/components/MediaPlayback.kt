package com.cvs.launch.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import android.widget.VideoView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.cvs.launch.data.AppPrefs
import java.util.Locale

/** Where a media item came from. */
enum class MediaSource { PHONE, USB }

/** A single audio/video entry played inside the centre panel. */
data class MediaItem(
    val uri: Uri,
    val title: String,
    val isVideo: Boolean,
    val source: MediaSource
)

private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "opus")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "m4v", "mov")
private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "bmp")

private fun extensionOf(name: String): String =
    name.substringAfterLast('.', "").lowercase(Locale.ROOT)

/**
 * Returns true for video, false for audio, null when the file is not a
 * supported media file. MIME type is preferred, extension is the fallback
 * (USB sticks often report application/octet-stream).
 */
fun mediaKind(name: String, mime: String): Boolean? {
    val ext = extensionOf(name)
    val mimeLower = mime.lowercase(Locale.ROOT)
    return when {
        mimeLower.startsWith("video/") || ext in VIDEO_EXTENSIONS -> true
        mimeLower.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> false
        else -> null
    }
}

/** Recursively scans a SAF document tree (USB / OTG storage). */
object MediaLibrary {

    fun scanTree(context: Context, tree: Uri): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val seen = mutableSetOf<String>()

        fun walk(parentDocumentId: String, depth: Int) {
            if (depth > 8) return
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocumentId)
            }.getOrNull() ?: return
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        if (!seen.add(id)) continue
                        val name = cursor.getString(1) ?: ""
                        val mime = cursor.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            walk(id, depth + 1)
                        } else {
                            val kind = mediaKind(name, mime) ?: continue
                            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                            result.add(
                                MediaItem(
                                    uri = uri,
                                    title = name.substringBeforeLast('.', name).ifBlank { name },
                                    isVideo = kind,
                                    source = MediaSource.USB
                                )
                            )
                        }
                    }
                }
            }.onFailure { Log.w("MediaLibrary", "scan failed: ${it.message}") }
        }

        runCatching {
            walk(DocumentsContract.getTreeDocumentId(tree), 0)
        }.onFailure { Log.w("MediaLibrary", "tree scan failed: ${it.message}") }

        return result.sortedWith(compareBy({ it.isVideo }, { it.title.lowercase(Locale.ROOT) }))
    }

    /** Finds the first image document in the root of a picked folder (logo folders). */
    fun firstImageInTree(context: Context, tree: Uri): Uri? {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return null
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        }.getOrNull() ?: return null
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: ""
                    val mime = cursor.getString(2) ?: ""
                    val isImage = mime.startsWith("image/") || extensionOf(name) in IMAGE_EXTENSIONS
                    if (isImage) return@use DocumentsContract.buildDocumentUriUsingTree(tree, id)
                }
                null
            }
        }.getOrNull()
    }

    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    fun itemsFromUris(context: Context, uris: List<Uri>): List<MediaItem> = uris.mapNotNull { uri ->
        val name = displayName(context, uri) ?: uri.lastPathSegment ?: "Media"
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: ""
        val kind = mediaKind(name, mime) ?: return@mapNotNull null
        MediaItem(
            uri = uri,
            title = name.substringBeforeLast('.', name).ifBlank { name },
            isVideo = kind,
            source = MediaSource.PHONE
        )
    }
}

/**
 * Owns playback for the centre square. Audio uses [MediaPlayer], video uses a
 * [VideoView] that is embedded by the panel. Audio focus is requested so calls
 * and navigation prompts pause/resume playback correctly.
 */
class MediaPlaybackController(
    private val context: Context,
    private val prefs: AppPrefs
) {
    var items by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(0)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    /** "usb" or "read" when playback failed; the panel maps it to a localised hint. */
    var errorKind by mutableStateOf<String?>(null)
    var showPlaylist by mutableStateOf(false)
    var webUrl by mutableStateOf<String?>(null)
    var webNote by mutableStateOf<String?>(null)
        private set
    var webAppPackage by mutableStateOf<String?>(null)
        private set
    /** True while the centre square shows the in-app YouTube search/player. */
    var youtubeOpen by mutableStateOf(false)
        private set

    val current: MediaItem? get() = items.getOrNull(currentIndex)
    val isVideo: Boolean get() = current?.isVideo == true
    val sourceLabel: MediaSource? get() = items.firstOrNull()?.source

    val videoView: VideoView = VideoView(context)

    private var audioPlayer: MediaPlayer? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var resumeAfterFocusGain = false
    private var released = false

    private val ejectReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (items.none { it.source == MediaSource.USB }) return
            when (intent?.action) {
                Intent.ACTION_MEDIA_EJECT,
                Intent.ACTION_MEDIA_UNMOUNTED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    pausePlayback(abandonFocus = true)
                    errorKind = "usb"
                }
            }
        }
    }

    init {
        videoView.setBackgroundColor(android.graphics.Color.BLACK)
        videoView.setOnPreparedListener { mp ->
            if (released || current?.isVideo != true) return@setOnPreparedListener
            if (requestAudioFocus()) {
                runCatching { mp.start() }
                isPlaying = true
            }
            durationMs = runCatching { videoView.duration }.getOrDefault(0)
        }
        videoView.setOnCompletionListener {
            if (current?.isVideo == true) next()
        }
        videoView.setOnErrorListener { _, _, _ ->
            errorKind = "read"
            isPlaying = false
            true
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MEDIA_EJECT)
                addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            ContextCompat.registerReceiver(
                context, ejectReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    // ------------------------------------------------------------------ queue

    fun setQueue(newItems: List<MediaItem>, autoPlay: Boolean, startIndex: Int = 0) {
        stopPlayers()
        youtubeOpen = false
        webUrl = null
        webNote = null
        webAppPackage = null
        items = newItems
        currentIndex = if (newItems.isEmpty()) 0 else startIndex.coerceIn(0, newItems.lastIndex)
        errorKind = null
        positionMs = 0
        durationMs = 0
        if (autoPlay && newItems.isNotEmpty()) playCurrent()
    }

    fun playAt(index: Int) {
        if (index !in items.indices) return
        currentIndex = index
        playCurrent()
    }

    fun playCurrent() {
        val item = current ?: return
        stopPlayers()
        errorKind = null
        positionMs = 0
        durationMs = 0
        showPlaylist = false

        if (item.isVideo) {
            runCatching { videoView.setVideoURI(item.uri) }
                .onFailure { errorKind = if (it is SecurityException) "usb" else "read" }
        } else {
            val player = MediaPlayer()
            audioPlayer = player
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                player.setDataSource(context, item.uri)
                player.setOnPreparedListener { prepared ->
                    if (prepared !== audioPlayer) return@setOnPreparedListener
                    if (requestAudioFocus()) {
                        runCatching { prepared.start() }
                        isPlaying = true
                    }
                    durationMs = runCatching { prepared.duration }.getOrDefault(0)
                }
                player.setOnCompletionListener { finished ->
                    if (finished === audioPlayer) next()
                }
                player.setOnErrorListener { failed, _, _ ->
                    if (failed === audioPlayer) {
                        errorKind = "read"
                        isPlaying = false
                        stopPlayers()
                    }
                    true
                }
                player.prepareAsync()
            } catch (security: SecurityException) {
                errorKind = "usb"
                isPlaying = false
                stopPlayers()
            } catch (error: Exception) {
                errorKind = "read"
                isPlaying = false
                stopPlayers()
            }
        }
    }

    fun toggle() {
        if (isVideo) {
            if (isPlaying) {
                runCatching { videoView.pause() }
                isPlaying = false
                abandonAudioFocus()
            } else {
                if (requestAudioFocus()) {
                    runCatching { videoView.start() }
                    isPlaying = true
                }
            }
        } else {
            val player = audioPlayer ?: return
            if (isPlaying) {
                runCatching { player.pause() }
                isPlaying = false
                abandonAudioFocus()
            } else {
                if (requestAudioFocus()) {
                    runCatching { player.start() }
                    isPlaying = true
                }
            }
        }
    }

    fun pausePlayback(abandonFocus: Boolean = true) {
        if (isVideo) runCatching { videoView.pause() } else runCatching { audioPlayer?.pause() }
        isPlaying = false
        if (abandonFocus) abandonAudioFocus()
    }

    fun next() {
        if (items.isEmpty()) return
        currentIndex = (currentIndex + 1) % items.size
        playCurrent()
    }

    fun previous() {
        if (items.isEmpty()) return
        currentIndex = (currentIndex - 1 + items.size) % items.size
        playCurrent()
    }

    fun seekTo(ms: Int) {
        val target = ms.coerceIn(0, durationMs.coerceAtLeast(0))
        if (isVideo) runCatching { videoView.seekTo(target) } else runCatching { audioPlayer?.seekTo(target) }
        positionMs = target
    }

    /** Polled from the UI while playing. */
    fun refreshPosition() {
        if (!isPlaying) return
        runCatching {
            if (isVideo) {
                positionMs = videoView.currentPosition
                if (durationMs <= 0) durationMs = videoView.duration
            } else {
                audioPlayer?.let { player ->
                    positionMs = player.currentPosition
                    if (durationMs <= 0) durationMs = player.duration
                }
            }
        }.onFailure {
            if (it is SecurityException) {
                errorKind = "usb"
                pausePlayback()
            }
        }
    }

    fun showWeb(url: String, note: String, appPackage: String? = null) {
        pausePlayback()
        stopPlayers()
        youtubeOpen = false
        items = emptyList()
        webUrl = url
        webNote = note
        webAppPackage = appPackage
    }

    fun closeWeb() {
        webUrl = null
        webNote = null
        webAppPackage = null
    }

    /** Opens the in-app YouTube search list / iframe player in the centre square. */
    fun openYouTube() {
        pausePlayback()
        stopPlayers()
        items = emptyList()
        webUrl = null
        webNote = null
        webAppPackage = null
        youtubeOpen = true
    }

    fun closeYouTube() {
        youtubeOpen = false
    }

    fun dismissError() {
        errorKind = null
    }

    fun release() {
        released = true
        stopPlayers()
        abandonAudioFocus()
        videoView.setOnPreparedListener(null)
        videoView.setOnCompletionListener(null)
        videoView.setOnErrorListener(null)
        runCatching { videoView.stopPlayback() }
        runCatching { context.unregisterReceiver(ejectReceiver) }
    }

    // ------------------------------------------------------------ internals

    private fun stopPlayers() {
        isPlaying = false
        val player = audioPlayer
        audioPlayer = null
        if (player != null) {
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        runCatching { videoView.stopPlayback() }
    }

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return true
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change -> handleFocusChange(change) }
            .build()
            .also { focusRequest = it }
        return runCatching {
            manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(true)
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        focusRequest?.let { runCatching { manager.abandonAudioFocusRequest(it) } }
    }

    private fun handleFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeAfterFocusGain = false
                pausePlayback(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeAfterFocusGain = isPlaying
                pausePlayback(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { audioPlayer?.setVolume(0.2f, 0.2f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { audioPlayer?.setVolume(1f, 1f) }
                if (resumeAfterFocusGain) {
                    resumeAfterFocusGain = false
                    if (isVideo) {
                        if (requestAudioFocus()) {
                            runCatching { videoView.start() }
                            isPlaying = true
                        }
                    } else {
                        val player = audioPlayer
                        if (player != null && requestAudioFocus()) {
                            runCatching { player.start() }
                            isPlaying = true
                        }
                    }
                }
            }
        }
    }
}
