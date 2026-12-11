package com.cvs.launch.core

import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent

data class MediaMeta(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val packageName: String
)

/**
 * Reads the active media session when notification access is available and
 * always controls playback through the system media key dispatcher, so the
 * transport buttons work with any music app (Bluetooth, Spotify, radio, ...).
 */
class MediaSessionHelper(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    fun current(): MediaMeta? {
        val sessions = runCatching {
            sessionManager?.getActiveSessions(null)
        }.getOrNull() ?: return fallback()
        val controller = sessions.asReversed().firstOrNull { it.playbackState != null } ?: return fallback()
        val metadata = controller.metadata
        val state = controller.playbackState
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        return MediaMeta(
            title = title ?: "",
            artist = artist ?: "",
            playing = state?.state == PlaybackState.STATE_PLAYING,
            packageName = controller.packageName
        )
    }

    private fun fallback(): MediaMeta? {
        val musicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
        return if (musicActive) MediaMeta("", "", true, "") else null
    }

    fun playPause() = dispatch(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    fun next() = dispatch(KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previous() = dispatch(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    fun dispatchMediaKeyEvent(event: KeyEvent) {
        runCatching { audioManager?.dispatchMediaKeyEvent(event) }
    }

    private fun dispatch(keyCode: Int) {
        runCatching {
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    /** Transport a raw controller when available (not used by default UI). */
    fun controller(): MediaController? = runCatching {
        sessionManager?.getActiveSessions(null)?.asReversed()?.firstOrNull { it.playbackState != null }
    }.getOrNull()
}