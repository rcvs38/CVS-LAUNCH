package com.cvs.launch.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import android.os.Build
import android.app.ActivityOptions
import androidx.compose.material3.Switch
import com.cvs.launch.core.LaunchableApp
import com.cvs.launch.data.AllAppsRepository
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.ui.theme.glossySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(packageName: String, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName)
                .toBitmap(112, 112)
                .asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Cvs.EmeraldLight, Cvs.EmeraldDark))),
            contentAlignment = Alignment.Center
        ) {
            Text("APP", color = Cvs.Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun InternalToolIcon(tool: AllAppsRepository.InternalTool, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Cvs.Amber, Cvs.AmberDeep))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Filled.Star,
            contentDescription = null,
            tint = Cvs.White,
            modifier = Modifier.size(size * 0.6f)
        )
    }
}

/**
 * Enhanced App Picker Dialog with:
 * - Top section: Category-specific favorites + internal tools
 * - Bottom section: "All Apps" tab with all installed apps
 * - Long press or "+" icon to pin/unpin favorites for the category
 */
@Composable
fun AppPickerDialog(
    title: String,
    apps: List<LaunchableApp>,
    onDismiss: () -> Unit,
    onPick: (LaunchableApp, Boolean) -> Unit,
    category: AllAppsRepository.FavoriteCategory = AllAppsRepository.FavoriteCategory.APPS,
    internalTools: List<AllAppsRepository.InternalTool> = emptyList()
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Favorites+Tools, 1 = All Apps

    // Load favorites for this category
    val favoritePackages by remember { mutableStateOf(AllAppsRepository.getFavorites(context, category)) }
    val favoriteApps = remember(favoritePackages) {
        apps.filter { it.packageName in favoritePackages }
            .sortedBy { favoritePackages.indexOf(it.packageName) }
    }

    val filteredAllApps = remember(query, apps) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.lowercase().contains(query.lowercase()) ||
                it.packageName.lowercase().contains(query.lowercase())
        }
    }

    val showFavoritesTab = (favoriteApps.isNotEmpty() || internalTools.isNotEmpty())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .glossySurface(corner = 22.dp)
                .padding(14.dp)
        ) {
            // Header with title and close
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.uppercase(),
                    color = Cvs.Mint,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                CircleIconButton(Icons.Filled.Close, strings.close, 34, onDismiss)
            }
            Spacer(Modifier.height(10.dp))

            // Search field
            CvsTextField(
                value = query,
                onValueChange = { query = it },
                label = strings.searchApps,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            // Tab row (Favorites+Tools / All Apps)
            if (showFavoritesTab) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Favorites + Tools Tab
                    TabButton(
                        text = strings.favorites,
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    // All Apps Tab
                    TabButton(
                        text = strings.allApps,
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // Content based on selected tab
            if (selectedTab == 0 && showFavoritesTab) {
                // FAVORITES + INTERNAL TOOLS SECTION
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Internal Tools (if any)
                    if (internalTools.isNotEmpty()) {
                        SectionHeader(strings.internalTools)
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(internalTools, key = { it.id }) { tool ->
                                InternalToolRow(
                                    tool = tool,
                                    onClick = {
                                        // Launch internal tool intent
                                        runCatching { context.startActivity(tool.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                        onDismiss()
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // Favorite Apps
                    if (favoriteApps.isNotEmpty()) {
                        SectionHeader(strings.favorites)
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(favoriteApps, key = { it.packageName }) { app ->
                                FavoriteAppRow(
                                    app = app,
                                    isFavorite = true,
                                    onLaunch = { onPick(app, false) },
                                    onSplitLaunch = { onPick(app, true) },
                                    onToggleFavorite = {
                                        val nowFav = AllAppsRepository.toggleFavorite(context, category, app.packageName)
                                        // Trigger recomposition by updating the list
                                    }
                                )
                            }
                        }
                    } else if (internalTools.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Star, null, tint = Cvs.TextDim, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(strings.noLaunchableApps, color = Cvs.TextDim, fontSize = 13.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(strings.longPressToPin, color = Cvs.TextDim, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else {
                // ALL APPS SECTION
                if (filteredAllApps.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(strings.noLaunchableApps, color = Cvs.TextDim, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredAllApps, key = { it.packageName }) { app ->
                            val isFav = app.packageName in favoritePackages
                            AllAppRow(
                                app = app,
                                isFavorite = isFav,
                                onLaunch = { onPick(app, false) },
                                onSplitLaunch = { onPick(app, true) },
                                onToggleFavorite = {
                                    val nowFav = AllAppsRepository.toggleFavorite(context, category, app.packageName)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            InfoText(strings.openInSplit + " · " + strings.openFullscreen + " · " + strings.longPressToPin)
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        color = Cvs.Amber,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
private fun TabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .glossySurface(corner = 12.dp, fill = if (selected) Cvs.ButtonBrush else Cvs.ButtonBrushDark)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Cvs.Mint else Cvs.TextDim,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InternalToolRow(
    tool: AllAppsRepository.InternalTool,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InternalToolIcon(tool, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                tool.label,
                color = Cvs.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Dahili Araç",
                color = Cvs.TextDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Cvs.Amber, Cvs.AmberDeep))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Star, contentDescription = "Internal", tint = Cvs.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FavoriteAppRow(
    app: LaunchableApp,
    isFavorite: Boolean,
    onLaunch: () -> Unit,
    onSplitLaunch: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onLaunch)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.packageName, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                color = Cvs.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.packageName,
                    color = Cvs.TextDim,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = Cvs.Amber, modifier = Modifier.size(12.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF073528))
                    .clickable(onClick = onSplitLaunch),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CallSplit, contentDescription = "Split", tint = Cvs.Mint, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(Cvs.Amber, Cvs.AmberDeep)))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = "Unpin", tint = Cvs.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun AllAppRow(
    app: LaunchableApp,
    isFavorite: Boolean,
    onLaunch: () -> Unit,
    onSplitLaunch: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = onLaunch)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.packageName, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                color = Cvs.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                app.packageName,
                color = Cvs.TextDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF073528))
                    .clickable(onClick = onSplitLaunch),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CallSplit, contentDescription = "Split", tint = Cvs.Mint, modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isFavorite) Brush.verticalGradient(listOf(Cvs.Amber, Cvs.AmberDeep)) else Cvs.ButtonBrushDark)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Unpin" else "Pin",
                    tint = if (isFavorite) Cvs.White else Cvs.Mint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Navigation App Picker Dialog with "Open in Side Screen" toggle.
 * When enabled (default), launches selected navigation app in split-screen/adjacent mode on API 24+.
 * When disabled, launches normally in fullscreen.
 */
@Composable
fun NavigationAppPickerDialog(
    title: String,
    apps: List<LaunchableApp>,
    onDismiss: () -> Unit,
    onPick: (LaunchableApp) -> Unit,
    internalTools: List<AllAppsRepository.InternalTool> = emptyList()
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    var openInSideScreen by remember { mutableStateOf(prefs.navigationOpenAdjacent) }
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Favorites+Tools, 1 = All Apps

    // Load favorites for navi category
    val favoritePackages by remember { mutableStateOf(AllAppsRepository.getFavorites(context, AllAppsRepository.FavoriteCategory.NAVI)) }
    val favoriteApps = remember(favoritePackages) {
        apps.filter { it.packageName in favoritePackages }
            .sortedBy { favoritePackages.indexOf(it.packageName) }
    }

    val filteredAllApps = remember(query, apps) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.lowercase().contains(query.lowercase()) ||
                it.packageName.lowercase().contains(query.lowercase())
        }
    }

    val showFavoritesTab = (favoriteApps.isNotEmpty() || internalTools.isNotEmpty())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .glossySurface(corner = 22.dp)
                .padding(14.dp)
        ) {
            // Header with title and close
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.uppercase(),
                    color = Cvs.Mint,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                CircleIconButton(Icons.Filled.Close, strings.close, 34, onDismiss)
            }
            Spacer(Modifier.height(8.dp))

            // "Yan Ekranda Aç" toggle switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glossySurface(corner = 12.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strings.openInSideScreen,
                        color = Cvs.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        strings.openInSideScreenHint,
                        color = Cvs.TextDim,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = openInSideScreen,
                    onCheckedChange = { newValue ->
                        openInSideScreen = newValue
                        prefs.navigationOpenAdjacent = newValue
                    },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = Cvs.Mint,
                        checkedTrackColor = Cvs.EmeraldLight.copy(alpha = 0.3f),
                        uncheckedThumbColor = Cvs.TextDim,
                        uncheckedTrackColor = Cvs.TextDim.copy(alpha = 0.3f)
                    )
                )
            }
            Spacer(Modifier.height(8.dp))

            // Search field
            CvsTextField(
                value = query,
                onValueChange = { query = it },
                label = strings.searchApps,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            // Tab row (Favorites+Tools / All Apps)
            if (showFavoritesTab) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Favorites + Tools Tab
                    TabButton(
                        text = strings.favorites,
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    // All Apps Tab
                    TabButton(
                        text = strings.allApps,
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // Content based on selected tab
            if (selectedTab == 0 && showFavoritesTab) {
                // FAVORITES + INTERNAL TOOLS SECTION
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Internal Tools (if any)
                    if (internalTools.isNotEmpty()) {
                        SectionHeader(strings.internalTools)
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(internalTools, key = { it.id }) { tool ->
                                InternalToolRow(
                                    tool = tool,
                                    onClick = {
                                        // Launch internal tool intent
                                        runCatching { context.startActivity(tool.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                        onDismiss()
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // Favorite Apps
                    if (favoriteApps.isNotEmpty()) {
                        SectionHeader(strings.favorites)
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(favoriteApps, key = { it.packageName }) { app ->
                                NavigationAppRow(
                                    app = app,
                                    openInSideScreen = openInSideScreen,
                                    onLaunch = { onPick(app) },
                                    onToggleFavorite = {
                                        val nowFav = AllAppsRepository.toggleFavorite(context, AllAppsRepository.FavoriteCategory.NAVI, app.packageName)
                                    },
                                    onDismiss = onDismiss
                                )
                            }
                        }
                    } else if (internalTools.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Star, null, tint = Cvs.TextDim, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(strings.noLaunchableApps, color = Cvs.TextDim, fontSize = 13.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(strings.longPressToPin, color = Cvs.TextDim, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else {
                // ALL APPS SECTION
                if (filteredAllApps.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(strings.noLaunchableApps, color = Cvs.TextDim, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredAllApps, key = { it.packageName }) { app ->
                            val isFav = app.packageName in favoritePackages
                            NavigationAppRow(
                                app = app,
                                openInSideScreen = openInSideScreen,
                                onLaunch = { onPick(app) },
                                onToggleFavorite = {
                                    val nowFav = AllAppsRepository.toggleFavorite(context, AllAppsRepository.FavoriteCategory.NAVI, app.packageName)
                                },
                                onDismiss = onDismiss
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            InfoText(strings.openInSplit + " · " + strings.openFullscreen + " · " + strings.longPressToPin)
        }
    }
}

@Composable
private fun NavigationAppRow(
    app: LaunchableApp,
    openInSideScreen: Boolean,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glossySurface(corner = 12.dp)
            .clickable(onClick = {
                // Launch with adjacent/split-screen if enabled and API >= 24
                if (openInSideScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val pm = context.packageManager
                    val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                    if (launchIntent != null) {
                        launchIntent.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        )
                        val options = ActivityOptions.makeBasic()
                        val launched = runCatching {
                            context.startActivity(launchIntent, options.toBundle())
                            true
                        }.getOrElse {
                            // Fallback: try without options bundle
                            runCatching {
                                context.startActivity(launchIntent)
                                true
                            }.getOrElse {
                                // Final fallback: fullscreen launch
                                val fallbackIntent = pm.getLaunchIntentForPackage(app.packageName)
                                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                if (fallbackIntent != null) {
                                    context.startActivity(fallbackIntent)
                                    true
                                } else false
                            }
                        }
                        if (launched) {
                            onDismiss()
                        } else {
                            // Show brief hint that side-by-side not supported
                            android.widget.Toast.makeText(context, strings.sideScreenNotSupported, android.widget.Toast.LENGTH_SHORT).show()
                            // Still launch in fullscreen as final fallback
                            val fallbackIntent = pm.getLaunchIntentForPackage(app.packageName)
                                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (fallbackIntent != null) {
                                context.startActivity(fallbackIntent)
                            }
                        }
                    }
                } else {
                    // Normal fullscreen launch
                    onLaunch()
                }
            })
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.packageName, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                color = Cvs.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                app.packageName,
                color = Cvs.TextDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Favorite toggle
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (app.packageName in AllAppsRepository.getFavorites(context, AllAppsRepository.FavoriteCategory.NAVI))
                    Brush.verticalGradient(listOf(Cvs.Amber, Cvs.AmberDeep))
                else Cvs.ButtonBrushDark)
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (app.packageName in AllAppsRepository.getFavorites(context, AllAppsRepository.FavoriteCategory.NAVI))
                    Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (app.packageName in AllAppsRepository.getFavorites(context, AllAppsRepository.FavoriteCategory.NAVI)) "Unpin" else "Pin",
                tint = if (app.packageName in AllAppsRepository.getFavorites(context, AllAppsRepository.FavoriteCategory.NAVI)) Cvs.White else Cvs.Mint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
}