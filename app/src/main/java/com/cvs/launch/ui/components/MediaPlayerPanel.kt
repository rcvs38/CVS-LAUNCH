package com.cvs.launch.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import com.cvs.launch.util.Format
import kotlinx.coroutines.delay

/**
 * Centre square: plays audio and video chosen from the phone or a USB stick.
 * Nothing is forwarded to an external player (no ACTION_VIEW).
 */
@Composable
fun MediaPlayerPanel(
    controller: MediaPlaybackController,
    onChangeUsbFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    LaunchedEffect(Unit) {
        while (true) {
            controller.refreshPosition()
            delay(250L)
        }
    }

    val webUrl = controller.webUrl
    if (webUrl != null) {
        WebContent(
            url = webUrl,
            appPackage = controller.webAppPackage,
            onClose = { controller.closeWeb() },
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0B3D2E), Cvs.Black),
                    radius = 1400f
                )
            )
    ) {
        // 1. Background: active car logo (audio / idle) or the video surface.
        if (controller.isVideo) {
            VideoSurface(controller, Modifier.fillMaxSize())
        } else {
            CarLogoArtwork(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentScale = ContentScale.Fit,
                alpha = if (controller.isPlaying) 0.45f else 0.88f
            )
        }

        // 2. Track title + source tag (hidden while the playlist is open).
        val current = controller.current
        if (current != null && !controller.showPlaylist) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
                    .padding(start = 14.dp, end = 52.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (current.isVideo) Icons.Filled.Videocam else Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Cvs.Mint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = current.title,
                    color = Cvs.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                SourceTag(current.source)
            }
        } else if (controller.items.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.noMediaSelected,
                    color = Cvs.MintDim,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = strings.centerMediaHint,
                    color = Cvs.TextDim.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // 3. Playlist overlay.
        if (controller.showPlaylist) {
            PlaylistOverlay(
                controller = controller,
                onChangeUsbFolder = onChangeUsbFolder,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .padding(bottom = 122.dp)
            )
        }

        // 4. Playlist toggle (small button, top-right).
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Cvs.GlossyBlack.copy(alpha = 0.85f))
                .clickable { controller.showPlaylist = !controller.showPlaylist },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (controller.showPlaylist) Icons.Filled.Close else Icons.Filled.QueueMusic,
                contentDescription = strings.playlist,
                tint = Cvs.Mint,
                modifier = Modifier.size(20.dp)
            )
        }

        // 5. Bottom controls: progress + transport.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (controller.items.isNotEmpty()) {
                val duration = controller.durationMs
                val fraction = if (duration > 0) {
                    (controller.positionMs.toFloat() / duration).coerceIn(0f, 1f)
                } else 0f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .pointerInput(duration) {
                            detectTapGestures { offset ->
                                if (duration > 0 && size.width > 0) {
                                    controller.seekTo((duration * (offset.x / size.width)).toInt())
                                }
                            }
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Cvs.EmeraldDark)
                    )
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Cvs.Mint)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = Format.mediaDuration(controller.positionMs.toLong()),
                        color = Cvs.TextDim,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = Format.mediaDuration(duration.toLong()),
                        color = Cvs.TextDim,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaCircleButton(
                    icon = Icons.Filled.SkipPrevious,
                    contentDescription = strings.previous,
                    size = 38.dp,
                    tint = Cvs.White,
                    onClick = { controller.previous() }
                )
                Spacer(Modifier.width(14.dp))
                MediaCircleButton(
                    icon = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = strings.playPause,
                    size = 46.dp,
                    tint = Cvs.Black,
                    background = Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0))),
                    onClick = { controller.toggle() }
                )
                Spacer(Modifier.width(14.dp))
                MediaCircleButton(
                    icon = Icons.Filled.SkipNext,
                    contentDescription = strings.next,
                    size = 38.dp,
                    tint = Cvs.White,
                    onClick = { controller.next() }
                )
            }

            controller.errorKind?.let { kind ->
                Text(
                    text = if (kind == "usb") strings.usbReselect else strings.mediaReadError,
                    color = Cvs.Danger,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SourceTag(source: MediaSource) {
    val strings = LocalStrings.current
    Text(
        text = if (source == MediaSource.USB) strings.sourceUsb else strings.sourcePhone,
        color = Cvs.Black,
        fontSize = 9.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Cvs.Mint)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun PlaylistOverlay(
    controller: MediaPlaybackController,
    onChangeUsbFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Cvs.EmeraldDark.copy(alpha = 0.94f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.playlist,
                color = Cvs.Mint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f)
            )
            if (controller.sourceLabel == MediaSource.USB) {
                TextButton(onClick = onChangeUsbFolder) {
                    Text(text = strings.usbFolderChange, color = Cvs.Mint, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        if (controller.items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = strings.mediaQueueEmpty, color = Cvs.TextDim, fontSize = 11.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(controller.items) { index, item ->
                    val selected = index == controller.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (selected) Cvs.Mint.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { controller.playAt(index) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.isVideo) Icons.Filled.Videocam else Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = if (selected) Cvs.Mint else Cvs.TextDim,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.title,
                            color = if (selected) Cvs.White else Cvs.TextDim,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Text(
                                text = Format.mediaDuration(controller.durationMs.toLong()),
                                color = Cvs.Mint,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    size: Dp,
    tint: Color,
    background: Brush = Cvs.ButtonBrush,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

/**
 * VideoView embedded with WRAP_CONTENT/wrap_content so its own onMeasure
 * keeps the aspect ratio: the picture is letterboxed, never cropped.
 */
@Composable
private fun VideoSurface(controller: MediaPlaybackController, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                val video = controller.videoView
                (video.parent as? ViewGroup)?.removeView(video)
                addView(
                    video,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                )
            }
        }
    )
}

/**
 * In-app WebView (YouTube). Two tiny controls only: close and hand the page
 * over to its native app. Full-screen video is supported via WebChromeClient.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebContent(
    url: String,
    appPackage: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val fullscreen = remember(context) { WebFullscreenHost(context.findActivity()) }

    val webView = remember(url) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null || callback == null) return
                    fullscreen.show(view, callback)
                }

                override fun onHideCustomView() {
                    fullscreen.hide()
                }
            }
            loadUrl(url)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching { fullscreen.hide() }
            runCatching { webView.stopLoading() }
            runCatching { webView.loadUrl("about:blank") }
            runCatching { webView.destroy() }
        }
    }

    fun openInApp() {
        var launched = false
        if (!appPackage.isNullOrBlank()) {
            val intent = context.packageManager.getLaunchIntentForPackage(appPackage)
            if (intent != null) {
                launched = runCatching {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
            }
        }
        if (!launched) {
            launched = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
        }
        if (launched) {
            onClose()
        } else {
            Toast.makeText(context, strings.noAppFound, Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Cvs.Black)) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WebSmallButton(Icons.Filled.Close, strings.close, onClose)
            WebSmallButton(Icons.Filled.OpenInNew, strings.openInApp, ::openInApp)
        }
    }
}

@Composable
private fun WebSmallButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Cvs.Mint, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            color = Cvs.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Hosts the WebView full-screen video view inside the activity window. */
private class WebFullscreenHost(private val activity: Activity?) {
    private var view: View? = null
    private var callback: WebChromeClient.CustomViewCallback? = null

    fun show(customView: View, customViewCallback: WebChromeClient.CustomViewCallback) {
        if (view != null) {
            customViewCallback.onCustomViewHidden()
            return
        }
        val decor = activity?.window?.decorView as? FrameLayout
        if (decor == null) {
            customViewCallback.onCustomViewHidden()
            return
        }
        view = customView
        callback = customViewCallback
        decor.addView(
            customView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    fun hide() {
        val decor = activity?.window?.decorView as? FrameLayout
        view?.let { decor?.removeView(it) }
        view = null
        callback?.onCustomViewHidden()
        callback = null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun fileName(uri: Uri): String? =
    uri.lastPathSegment?.let { name -> if (name.contains(".")) name.substringBeforeLast(".") else name }
