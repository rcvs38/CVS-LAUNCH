package com.cvs.launch.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface

/**
 * Bumped whenever the active logo changes, so the bottom badge and the centre
 * artwork refresh immediately (SharedPreferences itself is not observable).
 */
object CarLogoChange {
    var revision by mutableIntStateOf(0)
        private set

    fun bump() {
        revision++
    }
}

/**
 * Explicit markers stored in [AppPrefs.carLogoUri]. They let us distinguish
 * "nothing chosen yet" (show the bundled artwork) from an explicit "Yok" /
 * "Varsayılan" selection. A brand chosen in the current version is stored as
 * "brand:<name>"; a bare legacy brand key (for example "mercedes") is ignored
 * so old installs fall back to the bundled artwork.
 */
private const val LOGO_NONE = "none"
private const val LOGO_DEFAULT = "default"
private const val LOGO_BRAND_PREFIX = "brand:"

private fun brandMarker(brand: String): String = "$LOGO_BRAND_PREFIX$brand"

private fun brandFromMarker(value: String?): String? = value
    ?.takeIf { it.startsWith(LOGO_BRAND_PREFIX) }
    ?.removePrefix(LOGO_BRAND_PREFIX)
    ?.takeIf { it.isNotBlank() }

private sealed interface LogoState {
    data object None : LogoState
    data class BitmapLogo(val bitmap: ImageBitmap) : LogoState
    data class BrandLogo(val brand: String) : LogoState
}

private fun decodeBitmap(context: Context, uri: Uri, maxSize: Int = 900): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    var sample = 1
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
            sample *= 2
        }
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
}.getOrNull()

private fun logoBitmap(
    context: Context,
    drawableId: Int,
    clearEnclosedWhite: Boolean = true
): ImageBitmap? = runCatching {
    // Decode bitmaps at their native pixel size (inScaled = false) so a high
    // density screen does not blow the artwork up in memory. Vector drawables
    // fall back to a rendered bitmap.
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var raw = BitmapFactory.decodeResource(context.resources, drawableId, options)
    if (raw == null) {
        val drawable = ContextCompat.getDrawable(context, drawableId)
            ?: return@runCatching null
        raw = drawable.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
    }
    if (raw == null) return@runCatching null

    val longest = maxOf(raw.width, raw.height)
    val scaled = if (longest > 900) {
        val ratio = 900f / longest
        Bitmap.createScaledBitmap(
            raw,
            (raw.width * ratio).toInt().coerceAtLeast(1),
            (raw.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    } else {
        raw
    }
    processCarLogo(scaled, clearEnclosedWhite)
}.getOrNull()

private fun defaultLogoBitmap(context: Context): ImageBitmap? = runCatching {
    // Always decode at native pixel size so the bundled logo is not density
    // scaled before it reaches the centre square.
    BitmapFactory.decodeResource(
        context.resources,
        com.cvs.launch.R.drawable.car_logo_default,
        BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    )
}.getOrNull()?.let { processCarLogo(it) }

/** Bottom-bar button artwork: outer white only, the white bodywork stays intact. */
private fun carLogoButtonBitmap(context: Context): ImageBitmap? =
    logoBitmap(
        context,
        com.cvs.launch.R.drawable.car_logo_button,
        clearEnclosedWhite = false
    )

private fun silhouetteLogoBitmap(context: Context): ImageBitmap? =
    logoBitmap(context, com.cvs.launch.R.drawable.car_logo_silhouette)

private fun defaultLogoState(context: Context): LogoState {
    val bitmap = defaultLogoBitmap(context)
    return if (bitmap != null) LogoState.BitmapLogo(bitmap) else LogoState.None
}

private fun silhouetteLogoState(context: Context): LogoState {
    val bitmap = silhouetteLogoBitmap(context)
    return if (bitmap != null) LogoState.BitmapLogo(bitmap) else LogoState.None
}

/**
 * Cleans a car logo before it is placed in the centre square:
 *  1. Everything runs on a mutable ARGB_8888 copy with hasAlpha = true, so
 *     transparency is honoured even when the source was RGB_565/immutable.
 *  2. White areas are flood-filled to transparent: the outer background
 *     starting from every image border, plus (only when [clearEnclosedWhite]
 *     is true) the enclosed white pockets inside letters and emblems. A pixel
 *     only counts as white when r/g/b >= 225 and the chroma spread is <= 22,
 *     so coloured chrome reflections survive. The bottom-bar button passes
 *     false so its white bodywork is never pierced.
 *  3. Light neutral fringe pixels (min channel >= 195, chroma spread <= 22)
 *     that touch a transparent neighbour are feathered instead of leaving a
 *     hard white halo.
 *  4. The empty border is cropped using an alpha > 15 bounding box.
 *
 * Uses BitmapFactory + asImageBitmap only, no image loading library.
 */
private fun processCarLogo(
    source: Bitmap,
    clearEnclosedWhite: Boolean = true
): ImageBitmap? = runCatching {
    val bitmap = source.copy(Bitmap.Config.ARGB_8888, true) ?: source
    bitmap.setHasAlpha(true)
    val width = bitmap.width
    val height = bitmap.height
    if (width < 2 || height < 2) return@runCatching bitmap.asImageBitmap()

    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    fun alphaOf(pixel: Int): Int = (pixel ushr 24) and 0xFF
    fun isWhite(pixel: Int): Boolean {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return r >= 225 && g >= 225 && b >= 225 &&
            (maxOf(r, g, b) - minOf(r, g, b)) <= 22
    }

    if (pixels.any { alphaOf(it) > 0 }) {
        val visited = BooleanArray(pixels.size)
        val queue = IntArray(pixels.size)

        fun floodFillWhite(start: Int) {
            if (visited[start]) return
            visited[start] = true
            if (alphaOf(pixels[start]) == 0 || !isWhite(pixels[start])) return

            var head = 0
            var tail = 0
            queue[tail++] = start

            while (head < tail) {
                val index = queue[head++]
                pixels[index] = pixels[index] and 0x00FFFFFF
                val x = index % width
                val y = index / width

                fun enqueue(neighbour: Int) {
                    if (visited[neighbour]) return
                    visited[neighbour] = true
                    if (alphaOf(pixels[neighbour]) > 0 && isWhite(pixels[neighbour])) {
                        queue[tail++] = neighbour
                    }
                }

                if (x > 0) enqueue(index - 1)
                if (x < width - 1) enqueue(index + 1)
                if (y > 0) enqueue(index - width)
                if (y < height - 1) enqueue(index + width)
            }
        }

        // Outer background: seed from every white border pixel.
        for (x in 0 until width) {
            floodFillWhite(x)
            floodFillWhite((height - 1) * width + x)
        }
        for (y in 0 until height) {
            floodFillWhite(y * width)
            floodFillWhite(y * width + width - 1)
        }
        // Enclosed white pockets inside letters / emblems. The bottom-bar
        // button skips this so the white car body is not punched through.
        if (clearEnclosedWhite) {
            for (index in pixels.indices) {
                if (!visited[index] && alphaOf(pixels[index]) > 0 && isWhite(pixels[index])) {
                    floodFillWhite(index)
                }
            }
        }

        // Feather the light neutral fringe next to transparency.
        val softened = pixels.copyOf()
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val index = row + x
                val pixel = pixels[index]
                val alpha = alphaOf(pixel)
                if (alpha == 0) continue

                val touchesTransparent =
                    (x > 0 && alphaOf(pixels[index - 1]) == 0) ||
                        (x < width - 1 && alphaOf(pixels[index + 1]) == 0) ||
                        (y > 0 && alphaOf(pixels[index - width]) == 0) ||
                        (y < height - 1 && alphaOf(pixels[index + width]) == 0)
                if (!touchesTransparent) continue

                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val minChannel = minOf(r, g, b)
                val maxChannel = maxOf(r, g, b)
                if (minChannel < 195 || maxChannel - minChannel > 22) continue

                val strength = ((minChannel - 195) / 45f).coerceIn(0f, 1f)
                val softenedAlpha = (alpha * (1f - strength)).toInt().coerceIn(0, 255)
                softened[index] = (softenedAlpha shl 24) or (pixel and 0x00FFFFFF)
            }
        }
        softened.copyInto(pixels)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    // Crop transparent margins (alpha > 15).
    var minX = width
    var minY = height
    var maxX = -1
    var maxY = -1
    for (y in 0 until height) {
        val row = y * width
        for (x in 0 until width) {
            if (alphaOf(pixels[row + x]) > 15) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
    }
    if (maxX >= minX && maxY >= minY) {
        val croppedWidth = maxX - minX + 1
        val croppedHeight = maxY - minY + 1
        if (croppedWidth != width || croppedHeight != height || minX != 0 || minY != 0) {
            return@runCatching Bitmap.createBitmap(bitmap, minX, minY, croppedWidth, croppedHeight)
                .asImageBitmap()
        }
    }
    bitmap.asImageBitmap()
}.getOrNull() ?: source.asImageBitmap()

private fun brandMonogram(brand: String): String = when (brand) {
    "Mercedes" -> "M"
    "BMW" -> "BMW"
    "Volkswagen" -> "VW"
    "Audi" -> "A"
    "Opel" -> "O"
    "Ford" -> "F"
    "Renault" -> "R"
    "Toyota" -> "T"
    "Hyundai" -> "H"
    "Seat" -> "S"
    "Skoda" -> "Š"
    "Fiat" -> "F"
    "Peugeot" -> "P"
    "Volvo" -> "V"
    else -> brand.take(2).uppercase()
}

@Composable
private fun BrandEmblem(brand: String, modifier: Modifier = Modifier, alpha: Float = 1f) {
    BoxWithConstraints(
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center
    ) {
        val diameter = if (maxWidth < maxHeight) maxWidth else maxHeight
        Box(
            modifier = Modifier
                .size(diameter)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Cvs.EmeraldDark, Cvs.Black)
                    )
                )
                .border(2.dp, Cvs.Mint.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = brandMonogram(brand),
                color = Cvs.Mint,
                fontSize = (diameter.value * 0.26f).sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

/**
 * Shared artwork resolver: picked image, brand emblem, bundled default or the
 * generic silhouette for an explicit "Yok". Uses BitmapFactory +
 * asImageBitmap() only (no Coil).
 */
@Composable
fun CarLogoArtwork(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = 1f
) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val revision = CarLogoChange.revision

    val state = remember(revision) {
        val uriValue = prefs.carLogoUri
        when {
            // "Yok" explicitly asks for the generic green car silhouette.
            uriValue == LOGO_NONE -> silhouetteLogoState(context)
            // "Varsayılan" shows the bundled clean artwork.
            uriValue == LOGO_DEFAULT -> defaultLogoState(context)
            // Only a brand chosen in the current selector is drawn. Legacy
            // brand keys such as "mercedes" have no marker and fall through
            // to the bundled artwork below.
            brandFromMarker(uriValue) != null -> LogoState.BrandLogo(brandFromMarker(uriValue)!!)
            !uriValue.isNullOrBlank() -> {
                val bitmap = runCatching {
                    decodeBitmap(context, Uri.parse(uriValue))
                }.getOrNull()?.let { processCarLogo(it) }
                // A broken URI (permission lost, deleted file) falls back to
                // the bundled logo instead of leaving the square empty.
                if (bitmap != null) LogoState.BitmapLogo(bitmap)
                else defaultLogoState(context)
            }
            // No user artwork / URI / brand selection: force the bundled logo
            // instead of leaving the centre square empty.
            else -> defaultLogoState(context)
        }
    }

    when (state) {
        LogoState.None -> Unit
        is LogoState.BitmapLogo -> Image(
            bitmap = state.bitmap,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier.graphicsLayer { this.alpha = alpha }
        )
        is LogoState.BrandLogo -> BrandEmblem(
            brand = state.brand,
            modifier = modifier,
            alpha = alpha
        )
    }
}

/**
 * Compact, tappable selector button for the bottom bar. It always shows the
 * bundled [R.drawable.car_logo_button] artwork (never the selected brand /
 * folder / gallery logo) and only opens [CarLogoSelectorDialog]; the selected
 * logo is used exclusively as the centre-square background.
 */
@Composable
fun CarLogoBadge(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val buttonBitmap = remember(context) { carLogoButtonBitmap(context) }

    Box(
        modifier = modifier
            .size(34.dp)
            .glossySurface(corner = 10.dp)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (buttonBitmap != null) {
            Image(
                bitmap = buttonBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = Cvs.Mint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun CarLogoSelectorDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val prefs = remember { AppPrefs.get(context) }

    fun persistReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            persistReadPermission(uri)
            prefs.carLogoUri = uri.toString()
            prefs.carLogoFolderUri = null
            prefs.carLogoBrand = null
            CarLogoChange.bump()
            onDismiss()
        }
    }

    val pickFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            persistReadPermission(uri)
            prefs.carLogoFolderUri = uri.toString()
            val firstImage = MediaLibrary.firstImageInTree(context, uri)
            if (firstImage != null) {
                prefs.carLogoUri = firstImage.toString()
                prefs.carLogoBrand = null
            } else {
                Toast.makeText(context, strings.noLogosInFolder, Toast.LENGTH_SHORT).show()
            }
            CarLogoChange.bump()
            onDismiss()
        }
    }

    val brands = listOf(
        strings.brandMercedes, strings.brandBmw, strings.brandVw, strings.brandAudi,
        strings.brandOpel, strings.brandFord, strings.brandRenault, strings.brandToyota,
        strings.brandHyundai, strings.brandSeat, strings.brandSkoda, strings.brandFiat,
        strings.brandPeugeot, strings.brandVolvo
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .glossySurface(corner = 20.dp)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.selectCarLogo,
                    color = Cvs.Mint,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Cvs.GlossyBlack)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, strings.close, tint = Cvs.White, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Brand list (left)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = strings.searchLogos,
                        color = Cvs.TextDim,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(brands) { brand ->
                            val selected = prefs.carLogoUri == brandMarker(brand)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glossySurface(
                                        corner = 10.dp,
                                        fill = if (selected) Brush.verticalGradient(
                                            listOf(Cvs.Mint.copy(alpha = 0.22f), Cvs.EmeraldDark)
                                        ) else Cvs.ButtonBrush
                                    )
                                    .clickable {
                                        prefs.carLogoBrand = brand
                                        prefs.carLogoUri = brandMarker(brand)
                                        prefs.carLogoFolderUri = null
                                        CarLogoChange.bump()
                                        onDismiss()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrandEmblem(brand, Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = brand,
                                    color = Cvs.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Filled.Check, null, tint = Cvs.Mint, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                // Source options (right)
                Column(
                    modifier = Modifier.width(230.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val usingDefault = prefs.carLogoUri == LOGO_DEFAULT
                    val usingCustom = !prefs.carLogoUri.isNullOrBlank() &&
                        prefs.carLogoUri != LOGO_NONE && prefs.carLogoUri != LOGO_DEFAULT &&
                        brandFromMarker(prefs.carLogoUri) == null
                    LogoOption(
                        icon = Icons.Filled.FolderOpen,
                        title = strings.carLogoFolder,
                        subtitle = if (prefs.carLogoFolderUri != null) strings.logoFolderSelected
                        else strings.selectLogoFolderPrompt,
                        selected = prefs.carLogoFolderUri != null && usingCustom,
                        onClick = { pickFolderLauncher.launch(null) }
                    )
                    LogoOption(
                        icon = Icons.Filled.Image,
                        title = strings.pickFromGallery,
                        subtitle = strings.searchLogos,
                        selected = usingCustom,
                        onClick = { pickImageLauncher.launch(arrayOf("image/*")) }
                    )
                    LogoOption(
                        icon = Icons.Filled.Star,
                        title = strings.defaultLogo,
                        subtitle = "CVS",
                        selected = usingDefault,
                        onClick = {
                            prefs.carLogoUri = LOGO_DEFAULT
                            prefs.carLogoFolderUri = null
                            prefs.carLogoBrand = null
                            CarLogoChange.bump()
                            onDismiss()
                        }
                    )
                    LogoOption(
                        icon = Icons.Filled.Close,
                        title = strings.noLogo,
                        subtitle = "—",
                        selected = prefs.carLogoUri == LOGO_NONE,
                        onClick = {
                            prefs.carLogoUri = LOGO_NONE
                            prefs.carLogoFolderUri = null
                            prefs.carLogoBrand = null
                            CarLogoChange.bump()
                            onDismiss()
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(text = strings.cancel, color = Cvs.TextDim, fontSize = 12.sp)
            }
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
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(
                corner = 12.dp,
                fill = if (selected) Brush.verticalGradient(
                    listOf(Cvs.Mint.copy(alpha = 0.22f), Cvs.EmeraldDark)
                ) else Cvs.ButtonBrush
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (selected) Brush.verticalGradient(listOf(Cvs.Mint, Color(0xFF48DDB0)))
                    else Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (selected) Cvs.Black else Cvs.Mint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Cvs.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Cvs.TextDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(Icons.Filled.Check, null, tint = Cvs.Mint, modifier = Modifier.size(18.dp))
        }
    }
}
