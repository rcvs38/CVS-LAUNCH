package com.cvs.launch.ui.components

import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private sealed interface LogoState {
    data object None : LogoState
    data object Default : LogoState
    data class BitmapLogo(val bitmap: ImageBitmap) : LogoState
    data class BrandLogo(val brand: String) : LogoState
}

private fun decodeBitmap(context: Context, uri: Uri, maxSize: Int = 900): ImageBitmap? = runCatching {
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
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }?.asImageBitmap()
}.getOrNull()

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
 * Shared artwork resolver: single image, brand emblem, default vector or none.
 * Uses BitmapFactory + asImageBitmap() only (no Coil).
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
        when {
            prefs.carLogoUri == "none" -> LogoState.None
            !prefs.carLogoUri.isNullOrBlank() -> {
                val bitmap = runCatching {
                    decodeBitmap(context, Uri.parse(prefs.carLogoUri!!))
                }.getOrNull()
                if (bitmap != null) LogoState.BitmapLogo(bitmap) else LogoState.Default
            }
            !prefs.carLogoBrand.isNullOrBlank() -> LogoState.BrandLogo(prefs.carLogoBrand!!)
            else -> LogoState.Default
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
        LogoState.Default -> Image(
            painter = painterResource(id = com.cvs.launch.R.drawable.car_logo_default),
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier.graphicsLayer { this.alpha = alpha }
        )
    }
}

/** Compact, tappable logo badge for the bottom bar (no text inside). */
@Composable
fun CarLogoBadge(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val revision = CarLogoChange.revision
    val noLogo = remember(revision) { prefs.carLogoUri == "none" }

    Box(
        modifier = modifier
            .size(34.dp)
            .glossySurface(corner = 10.dp)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (noLogo) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Cvs.Mint, modifier = Modifier.size(18.dp))
        } else {
            CarLogoArtwork(modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
                            val selected = prefs.carLogoBrand == brand &&
                                prefs.carLogoUri.isNullOrBlank()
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
                                        prefs.carLogoUri = null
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
                    val usingDefault = prefs.carLogoUri == null && prefs.carLogoBrand == null
                    LogoOption(
                        icon = Icons.Filled.FolderOpen,
                        title = strings.carLogoFolder,
                        subtitle = if (prefs.carLogoFolderUri != null) strings.logoFolderSelected
                        else strings.selectLogoFolderPrompt,
                        selected = prefs.carLogoFolderUri != null && !prefs.carLogoUri.isNullOrBlank(),
                        onClick = { pickFolderLauncher.launch(null) }
                    )
                    LogoOption(
                        icon = Icons.Filled.Image,
                        title = strings.pickFromGallery,
                        subtitle = strings.searchLogos,
                        selected = !prefs.carLogoUri.isNullOrBlank() && prefs.carLogoUri != "none",
                        onClick = { pickImageLauncher.launch(arrayOf("image/*")) }
                    )
                    LogoOption(
                        icon = Icons.Filled.Star,
                        title = strings.defaultLogo,
                        subtitle = "CVS",
                        selected = usingDefault,
                        onClick = {
                            prefs.carLogoUri = null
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
                        selected = prefs.carLogoUri == "none",
                        onClick = {
                            prefs.carLogoUri = "none"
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
