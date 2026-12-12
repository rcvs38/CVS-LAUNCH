package com.cvs.launch.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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

    // YouTube replaces the whole centre square: local media/logo layers are
    // removed from the Compose tree instead of being drawn under the player.
    if (controller.youtubeOpen) {
        YoutubePanel(
            onClose = { controller.closeYouTube() },
            modifier = modifier
        )
        return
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
            .background(Cvs.Cyan)
    ) {
        // 1. Background: active car logo (audio / idle) or the video surface.
        if (controller.isVideo) {
            VideoSurface(controller, Modifier.fillMaxSize())
        } else {
            // Idle: prominent logo. Local audio playing: dimmed. Video and the
            // YouTube WebView never reach this branch, so the logo is hidden.
            // Keep the aspect ratio intact (Fit) and reserve room at the bottom
            // so the artwork never runs into the media transport buttons.
            CarLogoArtwork(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .padding(bottom = 108.dp),
                contentScale = ContentScale.Fit,
                alpha = if (controller.isPlaying) 0.45f else 0.92f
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
            // Single small line tucked into the bottom-left corner, on a
            // semi-transparent dark-emerald chip so it stays readable on the
            // turquoise background without covering the logo.
            Text(
                text = strings.noMediaSelected,
                color = Cvs.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 84.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF06261C).copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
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

        // 5. Bottom controls: progress + transport on a dark-emerald strip so
        //    they stay readable against the turquoise centre background.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Cvs.Emerald)
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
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
                            .background(Color.White.copy(alpha = 0.28f))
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
                        color = Cvs.White.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = Format.mediaDuration(duration.toLong()),
                        color = Cvs.White.copy(alpha = 0.85f),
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
 * In-app WebView (YouTube). Local search bar, close / open-in-app controls and
 * full-screen video via WebChromeClient. YouTube links stay inside the WebView;
 * cookies (including third-party) are enabled for sign-in and playback.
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
    var searchText by remember { mutableStateOf("") }

    fun loadSearch(webView: WebView) {
        val query = searchText.trim()
        if (query.isNotEmpty()) {
            webView.loadUrl("https://m.youtube.com/results?search_query=${Uri.encode(query)}")
        }
    }

    val webView = remember(url) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Use the installed (up-to-date) WebView/Chrome build but present
            // it as regular mobile Chrome rather than the "wv" WebView agent.
            val defaultAgent = settings.userAgentString
            if (!defaultAgent.isNullOrBlank()) {
                settings.userAgentString = defaultAgent.replace("; wv", "")
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val target = request.url ?: return false
                    val scheme = target.scheme?.lowercase()
                    // Keep every web page (YouTube, youtu.be, googlevideo and
                    // any linked page) inside this WebView.
                    if (scheme == "http" || scheme == "https") return false
                    // Hand app-specific schemes (intent://, market://) over.
                    return runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, target)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.isSuccess
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        Toast.makeText(context, strings.webLoadError, Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onReceivedSslError(
                    view: WebView,
                    handler: SslErrorHandler,
                    error: SslError
                ) {
                    // Never bypass certificate errors.
                    handler.cancel()
                    Toast.makeText(context, strings.webSslError, Toast.LENGTH_SHORT).show()
                }
            }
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
        Column(modifier = Modifier.fillMaxSize()) {
            // Local YouTube search bar (no page navigation needed).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Cvs.EmeraldDark)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = strings.searchYoutube,
                            color = Cvs.TextDim,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = Cvs.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { loadSearch(webView) }),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Cvs.White,
                        unfocusedTextColor = Cvs.White,
                        focusedContainerColor = Cvs.GlossyBlack,
                        unfocusedContainerColor = Cvs.GlossyBlack,
                        focusedBorderColor = Cvs.Mint,
                        unfocusedBorderColor = Cvs.Mint.copy(alpha = 0.45f),
                        cursorColor = Cvs.Mint,
                        focusedPlaceholderColor = Cvs.TextDim,
                        unfocusedPlaceholderColor = Cvs.TextDim
                    )
                )
                WebSmallButton(
                    icon = Icons.Filled.Search,
                    label = strings.search,
                    onClick = { loadSearch(webView) }
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
    }
}

private data class YoutubeResult(
    val videoId: String,
    val title: String,
    val channel: String
)

/**
 * Centre-square YouTube experience: local search (no API key), clickable
 * result list and a native iframe player. The WebView is hosted in its own
 * area, nothing is overlayed on the video, and it is destroyed on exit.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YoutubePanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<YoutubeResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<YoutubeResult?>(null) }
    var playerError by remember { mutableStateOf<Int?>(null) }
    var playerWebView by remember { mutableStateOf<WebView?>(null) }
    val view = LocalView.current

    /** Closes the soft keyboard even on Samsung, which ignores the Compose hints. */
    fun hideKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun openInApp() {
        val video = selected
        var launched = false
        if (video != null) {
            launched = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:${video.videoId}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
        }
        if (!launched) {
            val appIntent = context.packageManager
                .getLaunchIntentForPackage("com.google.android.youtube")
            if (appIntent != null) {
                launched = runCatching {
                    context.startActivity(appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
            }
        }
        if (!launched) {
            val fallback = if (video != null) {
                "https://www.youtube.com/watch?v=${video.videoId}"
            } else {
                "https://www.youtube.com"
            }
            launched = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(fallback))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
        }
        if (!launched) {
            Toast.makeText(context, strings.noAppFound, Toast.LENGTH_SHORT).show()
        }
    }

    fun runSearch() {
        val text = query.trim()
        if (text.isEmpty() || loading) return
        loading = true
        playerError = null
        showList = true
        scope.launch {
            val found = runCatching { searchYoutube(text) }.getOrElse { emptyList() }
            results = found
            loading = false
            searched = true
        }
    }

    fun submitSearch() {
        hideKeyboard()
        playerWebView?.requestFocus()
        runSearch()
    }

    Box(modifier = modifier.fillMaxSize().background(Cvs.Cyan)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top area: compact search row + compact action row.
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: search field + clear button on a dark-emerald strip.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(Cvs.Emerald)
                        .border(1.dp, Color(0xFF7FFFD4)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp)
                            .onFocusChanged { state ->
                                if (state.isFocused) playerWebView?.clearFocus()
                            },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = strings.searchYoutube,
                                        color = Color(0xFFB8E6D8),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(38.dp)
                            .clickable {
                                query = ""
                                hideKeyboard()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = Color(0xFF7FFFD4),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                // Row 2: Ara / Liste / Uyg. / Kapat.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WebSmallButton(
                        icon = Icons.Filled.Search,
                        label = strings.search,
                        onClick = { submitSearch() },
                        horizontalPadding = 10.dp
                    )
                    WebSmallButton(
                        icon = Icons.Filled.QueueMusic,
                        label = strings.youtubeList,
                        onClick = {
                            hideKeyboard()
                            if (selected != null) showList = true
                        }
                    )
                    WebSmallButton(
                        icon = Icons.Filled.OpenInNew,
                        label = strings.youtubeAppShort,
                        onClick = {
                            hideKeyboard()
                            openInApp()
                        },
                        highlight = playerError != null
                    )
                    WebSmallButton(
                        icon = Icons.Filled.Close,
                        label = strings.close,
                        onClick = {
                            hideKeyboard()
                            onClose()
                        }
                    )
                }
            }

            playerError?.let { code ->
                Text(
                    text = "${strings.error}: $code",
                    color = Cvs.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Cvs.Amber)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { hideKeyboard() })
                    }
            ) {
                val video = selected
                if (video != null && !showList) {
                    YoutubeWebPlayer(
                        videoId = video.videoId,
                        onError = { playerError = it },
                        onReady = { playerWebView = it },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Cvs.Emerald, strokeWidth = 2.dp)
                        }
                        results.isNotEmpty() -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(results) { _, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            hideKeyboard()
                                            selected = item
                                            playerError = null
                                            showList = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Cvs.Emerald),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = Cvs.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = Color(0xFF06261C),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.channel,
                                            color = Color(0xFF0B533B),
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        searched -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = strings.noResults, color = Color(0xFF06261C), fontSize = 12.sp)
                        }
                        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.youtubeSearchHint,
                                color = Color(0xFF06261C),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YoutubeWebPlayer(
    videoId: String,
    onError: (Int) -> Unit,
    onReady: (WebView?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fullscreen = remember(context) { WebFullscreenHost(context.findActivity()) }
    val currentOnError = rememberUpdatedState(onError)
    val bridge = remember(videoId) {
        CvsYtBridge { code -> currentOnError.value(code) }
    }

    val webView = remember(videoId) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            addJavascriptInterface(bridge, "CvsYT")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val target = request.url
                    val scheme = target.scheme?.lowercase(Locale.ROOT).orEmpty()
                    // Never navigate out to the YouTube app; the iframe owns playback.
                    if (scheme == "intent" || target.toString().startsWith("vnd.youtube:")) {
                        return true
                    }
                    if (scheme == "http" || scheme == "https") {
                        val host = target.host?.lowercase(Locale.ROOT).orEmpty()
                        val youtubeHost = host == "youtube.com" || host.endsWith(".youtube.com") ||
                            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com") ||
                            host == "youtu.be" || host.endsWith(".youtu.be") ||
                            host == "googlevideo.com" || host.endsWith(".googlevideo.com") ||
                            host == "ytimg.com" || host.endsWith(".ytimg.com")
                        return !youtubeHost
                    }
                    return true
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        Log.w("CVS_YT", "webError=${error.errorCode} ${error.description}")
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null || callback == null) return
                    fullscreen.show(view, callback)
                }

                override fun onHideCustomView() {
                    fullscreen.hide()
                }
            }

            val origin = "https://" + context.packageName
            loadDataWithBaseURL(
                origin,
                buildYoutubePlayerHtml(origin, videoId),
                "text/html",
                "utf-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onReady(webView)
        onDispose {
            onReady(null)
            runCatching { fullscreen.hide() }
            runCatching { webView.stopLoading() }
            runCatching { webView.destroy() }
        }
    }

    AndroidView(factory = { webView }, modifier = modifier.fillMaxSize())
}

/** JS -> native bridge so playback state and error codes land in logcat. */
private class CvsYtBridge(private val onError: (Int) -> Unit) {
    @JavascriptInterface
    fun onStateChange(state: String) {
        Log.i("CVS_YT", "onStateChange=$state")
    }

    @JavascriptInterface
    fun onError(code: String) {
        Log.e("CVS_YT", "onError=$code")
        code.toIntOrNull()?.let(onError)
    }
}

private fun buildYoutubePlayerHtml(origin: String, videoId: String): String = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="referrer" content="strict-origin-when-cross-origin" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
  html, body { margin: 0; padding: 0; height: 100%; background: #000; overflow: hidden; }
  #player { position: absolute; top: 0; left: 0; width: 100%; height: 100%; }
</style>
</head>
<body>
<div id="player"></div>
<script>
  var tag = document.createElement('script');
  tag.src = "https://www.youtube.com/iframe_api";
  var firstScriptTag = document.getElementsByTagName('script')[0];
  firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);
  var player;
  function report(name, value) {
    try {
      if (window.CvsYT && CvsYT[name]) CvsYT[name](String(value));
    } catch (e) {}
  }
  function onYouTubeIframeAPIReady() {
    player = new YT.Player('player', {
      height: '100%',
      width: '100%',
      videoId: '$videoId',
      playerVars: {
        autoplay: 1,
        controls: 1,
        rel: 0,
        playsinline: 1,
        origin: '$origin'
      },
      events: {
        onReady: function (e) { try { e.target.playVideo(); } catch (err) {} },
        onStateChange: function (e) { report('onStateChange', e.data); },
        onError: function (e) { report('onError', e.data); }
      }
    });
  }
</script>
</body>
</html>
""".trimIndent()

private suspend fun searchYoutube(query: String): List<YoutubeResult> =
    withContext(Dispatchers.IO) {
        val encoded = Uri.encode(query)
        val connection = (
            URL("https://www.youtube.com/results?search_query=$encoded&hl=en&gl=US")
                .openConnection() as HttpURLConnection
            ).apply {
            connectTimeout = 15000
            readTimeout = 15000
            requestMethod = "GET"
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            )
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        }
        try {
            val html = connection.inputStream.bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            parseYoutubeResults(html)
        } finally {
            connection.disconnect()
        }
    }

private fun parseYoutubeResults(html: String): List<YoutubeResult> {
    val normalized = normalizeYoutubeHtml(html)
    val results = mutableListOf<YoutubeResult>()
    val seen = mutableSetOf<String>()

    val idRegex = Regex("\"videoId\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"")
    val titleRegex = Regex(
        "\"headline\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""
    )
    val channelRegex = Regex(
        "\"shortBylineText\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""
    )

    fun collect(items: List<MatchResult>, titleField: Regex, channelField: Regex) {
        items.forEachIndexed { index, match ->
            if (results.size >= 30) return
            val end = items.getOrNull(index + 1)?.range?.first
                ?: minOf(normalized.length, match.range.first + 12000)
            val chunk = normalized.substring(match.range.first, end)
            val videoId = idRegex.find(chunk)?.groupValues?.get(1) ?: return@forEachIndexed
            if (!seen.add(videoId)) return@forEachIndexed
            val title = titleField.find(chunk)?.groupValues?.get(1)
                ?.let(::decodeJsonString)
                ?.takeIf { it.isNotBlank() }
                ?: "YouTube · $videoId"
            val channel = channelField.find(chunk)?.groupValues?.get(1)
                ?.let(::decodeJsonString)
                ?.takeIf { it.isNotBlank() }
                ?: "YouTube"
            results.add(YoutubeResult(videoId, title, channel))
        }
    }

    // Current desktop/mobile layout: videoWithContextRenderer + headline.
    val withContext = Regex("\"videoWithContextRenderer\"\\s*:\\s*\\{")
        .findAll(normalized).toList()
    if (withContext.isNotEmpty()) {
        collect(withContext, titleRegex, channelRegex)
    }

    // Classic layout (and last-resort) still uses videoRenderer / title / ownerText.
    if (results.isEmpty()) {
        val classic = Regex("\"videoRenderer\"\\s*:\\s*\\{")
            .findAll(normalized).toList()
        collect(
            classic,
            Regex("\"title\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""),
            Regex("\"ownerText\"\\s*:\\s*\\{\\s*\"runs\"\\s*:\\s*\\[\\s*\\{\\s*\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        )
    }

    if (results.isEmpty()) {
        var pos = 0
        while (results.size < 30) {
            val match = idRegex.find(normalized, pos) ?: break
            pos = match.range.last + 1
            val videoId = match.groupValues[1]
            if (seen.add(videoId)) {
                results.add(YoutubeResult(videoId, "YouTube · $videoId", "YouTube"))
            }
        }
    }
    return results
}

/**
 * YouTube sometimes embeds ytInitialData as a JS string literal with \xNN
 * escapes (consent-bump pages). Decode just enough so the JSON shape is
 * regex-parsable without pulling in an HTML/JS parser.
 */
private fun normalizeYoutubeHtml(html: String): String {
    if (!html.contains("\\x22")) return html
    return html
        .replace("\\x22", "\"")
        .replace("\\x7b", "{")
        .replace("\\x7d", "}")
        .replace("\\x5b", "[")
        .replace("\\x5d", "]")
        .replace("\\x3a", ":")
        .replace("\\x2f", "/")
        .replace("\\x3d", "=")
        .replace("\\x3f", "?")
        .replace("\\x26", "&")
        .replace("\\x25", "%")
        .replace("\\x2c", ",")
        .replace("\\u0026", "&")
        .replace("\\/", "/")
}

private fun decodeJsonString(raw: String): String = runCatching {
    JSONTokener("\"$raw\"").nextValue() as String
}.getOrDefault(raw)

@Composable
private fun WebSmallButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    highlight: Boolean = false,
    horizontalPadding: Dp = 8.dp
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (highlight) Brush.verticalGradient(listOf(Cvs.Amber, Cvs.AmberDeep))
                else Brush.verticalGradient(listOf(Cvs.Emerald, Cvs.Emerald))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (highlight) Cvs.Black else Cvs.White,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            color = if (highlight) Cvs.Black else Cvs.White,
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
