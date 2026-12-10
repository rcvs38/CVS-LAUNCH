package com.cvs.launch.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cvs.launch.BuildConfig
import com.cvs.launch.core.GitHubPublisher
import com.cvs.launch.core.OtaUpdater
import com.cvs.launch.core.UpdateCheckResult
import com.cvs.launch.core.UpdateInfo
import com.cvs.launch.data.AdminStore
import com.cvs.launch.data.AppPrefs
import com.cvs.launch.i18n.LocalStrings
import com.cvs.launch.ui.components.CvsButton
import com.cvs.launch.ui.components.CvsTextField
import com.cvs.launch.ui.components.InfoText
import com.cvs.launch.ui.components.ScreenScaffold
import com.cvs.launch.ui.components.SectionCard
import com.cvs.launch.ui.theme.Cvs
import com.cvs.launch.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminLoginScreen(
    onBack: () -> Unit,
    onUnlocked: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val store = remember { AdminStore.get(context) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        title = strings.adminLogin,
        subtitle = strings.appName,
        onBack = onBack
    ) {
        SectionCard(title = strings.security, icon = Icons.Filled.Lock) {
            CvsTextField(
                value = password,
                onValueChange = { password = it; error = null },
                label = strings.enterPassword,
                password = true
            )
            if (error != null) {
                Text(error!!, color = Cvs.Danger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CvsButton(
                    text = strings.adminLogin,
                    onClick = {
                        if (checking) return@CvsButton
                        checking = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { store.verifyPassword(password) }
                            checking = false
                            if (ok) onUnlocked() else error = strings.wrongPassword
                        }
                    },
                    modifier = Modifier.weight(1f),
                    accent = true,
                    enabled = password.isNotBlank() && !checking
                )
                if (checking) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Cvs.Mint,
                        strokeWidth = 2.dp
                    )
                }
            }
            InfoText(strings.defaultPasswordHint)
            InfoText(strings.adminHint)
        }
    }
}

@Composable
fun AdminPanelScreen(
    onBack: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenContacts: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val adminStore = remember { AdminStore.get(context) }
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()

    var repo by remember { mutableStateOf(prefs.repo) }
    var token by remember { mutableStateOf(adminStore.githubToken) }
    var showPasswordDialog by remember { mutableStateOf(false) }

    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var installNote by remember { mutableStateOf<String?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var canInstall by remember { mutableStateOf(OtaUpdater.canInstall(context)) }

    var publishTag by remember { mutableStateOf("v${BuildConfig.VERSION_NAME}") }
    var publishNotes by remember { mutableStateOf("") }
    var publishing by remember { mutableStateOf(false) }
    var publishUrl by remember { mutableStateOf<String?>(null) }
    var publishErrorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            canInstall = OtaUpdater.canInstall(context)
            delay(2000L)
        }
    }

    fun refreshCheck() {
        if (checking) return
        checking = true
        checkResult = null
        downloadError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                OtaUpdater.checkForUpdate(
                    repo = AppPrefs.get(context).repo,
                    token = AdminStore.get(context).githubToken
                )
            }
            checkResult = result
            checking = false
            AppPrefs.get(context).lastUpdateCheck = System.currentTimeMillis()
        }
    }

    fun downloadUpdate(info: UpdateInfo) {
        if (downloading) return
        downloading = true
        progress = 0
        installNote = null
        downloadError = null
        scope.launch {
            val fileResult = withContext(Dispatchers.IO) {
                OtaUpdater.download(context, info) { p -> progress = p }
            }
            if (fileResult.isSuccess) {
                val outcome = withContext(Dispatchers.IO) {
                    OtaUpdater.install(context, fileResult.getOrThrow())
                }
                when (outcome) {
                    com.cvs.launch.core.InstallOutcome.STARTED ->
                        installNote = strings.installStarted
                    com.cvs.launch.core.InstallOutcome.NEED_PERMISSION ->
                        installNote = strings.installPermissionNeeded
                    com.cvs.launch.core.InstallOutcome.FAILED ->
                        downloadError = strings.error
                }
            } else {
                downloadError = "${strings.downloadFailed}: ${fileResult.exceptionOrNull()?.message.orEmpty()}"
            }
            downloading = false
        }
    }

    fun publishRelease() {
        if (publishing) return
        if (token.isBlank()) {
            publishErrorMsg = strings.tokenRequired
            return
        }
        publishing = true
        publishErrorMsg = null
        publishUrl = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                GitHubPublisher.publish(
                    context = context,
                    repoInput = AppPrefs.get(context).repo,
                    token = AdminStore.get(context).githubToken,
                    tag = publishTag,
                    notes = publishNotes,
                    apkFile = GitHubPublisher.currentApkFile(context)
                )
            }
            if (result.isSuccess) {
                val value = result.getOrThrow()
                publishUrl = value.htmlUrl
                adminStore.lastPublishedTag = value.tag
                Toast.makeText(context, strings.published, Toast.LENGTH_LONG).show()
            } else {
                publishErrorMsg = "${strings.publishFailed}: ${result.exceptionOrNull()?.message.orEmpty()}"
            }
            publishing = false
        }
    }

    ScreenScaffold(
        title = strings.adminPanel,
        subtitle = "${strings.version} ${BuildConfig.VERSION_NAME}",
        onBack = onBack
    ) {
        SectionCard(title = strings.security, icon = Icons.Filled.Lock) {
            InfoText(
                if (strings.lang.code == "de")
                    "Das Passwort wird als PBKDF2-Hash in EncryptedSharedPreferences gespeichert."
                else
                    "Şifre, PBKDF2 özeti olarak EncryptedSharedPreferences içinde saklanır."
            )
            CvsButton(
                text = strings.changePassword,
                icon = Icons.Filled.Security,
                onClick = { showPasswordDialog = true },
                modifier = Modifier.fillMaxWidth(),
                accent = true
            )
        }

        SectionCard(title = strings.githubIntegration, icon = Icons.Filled.Settings) {
            CvsTextField(
                value = repo,
                onValueChange = { repo = it },
                label = strings.repoAddress
            )
            CvsTextField(
                value = token,
                onValueChange = { token = it },
                label = strings.githubToken,
                password = true
            )
            InfoText(strings.repoHint + " · " + strings.tokenHint)
            CvsButton(
                text = strings.saveSettings,
                onClick = {
                    prefs.repo = repo
                    adminStore.githubToken = token
                    repo = prefs.repo
                    Toast.makeText(context, strings.saved, Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard(title = strings.otaTitle, icon = Icons.Filled.SystemUpdate) {
            InfoText(strings.otaDesc)
            Row {
                Text(strings.currentVersion, color = Cvs.TextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(BuildConfig.VERSION_NAME, color = Cvs.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row {
                Text(strings.repository, color = Cvs.TextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(prefs.repo, color = Cvs.Mint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CvsButton(
                    text = if (checking) strings.checking else strings.checkUpdates,
                    icon = Icons.Filled.Refresh,
                    onClick = { refreshCheck() },
                    modifier = Modifier.weight(1f),
                    compact = true,
                    enabled = !checking && !downloading
                )
            }
            CvsButton(
                text = strings.openGitHub,
                icon = Icons.Filled.OpenInNew,
                onClick = { openUrl(context, "https://github.com/${prefs.repo}") },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )

            when (val result = checkResult) {
                null -> Unit
                is UpdateCheckResult.Available -> {
                    Text(
                        "${strings.newVersionAvailable}: ${result.info.tag}",
                        color = Cvs.Mint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${result.info.apkName} · ${Format.apkSize(result.info.apkSize)}",
                        color = Cvs.TextDim,
                        fontSize = 10.sp
                    )
                    if (result.info.notes.isNotBlank()) {
                        Text(
                            result.info.notes,
                            color = Cvs.White,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canInstall) {
                        CvsButton(
                            text = if (downloading) "${strings.downloading} %$progress" else strings.downloadAndInstall,
                            icon = Icons.Filled.Download,
                            onClick = { downloadUpdate(result.info) },
                            modifier = Modifier.fillMaxWidth(),
                            accent = true,
                            enabled = !downloading
                        )
                    } else {
                        Text(strings.installPermissionNeeded, color = Cvs.Amber, fontSize = 10.sp)
                        CvsButton(
                            text = strings.grantInstallPermission,
                            onClick = { OtaUpdater.openInstallPermissionSettings(context) },
                            modifier = Modifier.fillMaxWidth(),
                            compact = true
                        )
                    }
                    if (downloading) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = Cvs.Mint,
                            trackColor = Cvs.EmeraldDark
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, null, tint = Cvs.Mint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${strings.upToDate} (${result.latestTag})",
                            color = Cvs.Mint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                is UpdateCheckResult.NoRelease -> {
                    Text(strings.noRelease, color = Cvs.Amber, fontSize = 11.sp)
                }
                is UpdateCheckResult.Failed -> {
                    Text("${strings.checkFailed}: ${result.message}", color = Cvs.Danger, fontSize = 11.sp)
                }
            }
            installNote?.let { note ->
                Text(note, color = Cvs.Mint, fontSize = 11.sp)
                if (note == strings.installPermissionNeeded) {
                    CvsButton(
                        text = strings.grantInstallPermission,
                        onClick = { OtaUpdater.openInstallPermissionSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
            }
            downloadError?.let { Text(it, color = Cvs.Danger, fontSize = 10.sp) }
        }

        SectionCard(title = strings.publishUpdate, icon = Icons.Filled.SystemUpdate) {
            CvsTextField(
                value = publishTag,
                onValueChange = { publishTag = it },
                label = strings.releaseVersion
            )
            CvsTextField(
                value = publishNotes,
                onValueChange = { publishNotes = it },
                label = strings.releaseNotes,
                singleLine = false
            )
            InfoText(strings.publishHint)
            CvsButton(
                text = if (publishing) strings.publishing else strings.publishUpdate,
                icon = Icons.Filled.Download,
                onClick = { publishRelease() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !publishing && token.isNotBlank(),
                accent = true
            )
            if (token.isBlank()) InfoText(strings.tokenRequired)
            publishUrl?.let { url ->
                Text("${strings.published}: $url", color = Cvs.Mint, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                CvsButton(
                    text = strings.openGitHub,
                    icon = Icons.Filled.OpenInNew,
                    onClick = { openUrl(context, url) },
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
            }
            publishErrorMsg?.let { Text(it, color = Cvs.Danger, fontSize = 10.sp) }
        }

        SectionCard(title = strings.system, icon = Icons.Filled.Settings) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CvsButton(
                    text = strings.bluetoothDevices,
                    icon = Icons.Filled.Bluetooth,
                    onClick = onOpenBluetooth,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
                CvsButton(
                    text = strings.contacts,
                    icon = Icons.Filled.Contacts,
                    onClick = onOpenContacts,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CvsButton(
                    text = strings.setAsHome,
                    onClick = onSetDefaultLauncher,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
                CvsButton(
                    text = strings.permissions,
                    onClick = onRequestPermissions,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
            InfoText("${strings.version}: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}")
        }
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSave = { old, new, confirm ->
                when {
                    new.length < 4 -> strings.minPassword
                    new != confirm -> strings.passwordMismatch
                    !AdminStore.get(context).changePassword(old, new) -> strings.wrongPassword
                    else -> {
                        Toast.makeText(context, strings.passwordChanged, Toast.LENGTH_LONG).show()
                        showPasswordDialog = false
                        null
                    }
                }
            }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSave: (old: String, new: String, confirm: String) -> String?
) {
    val strings = LocalStrings.current
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cvs.Emerald,
        titleContentColor = Cvs.Mint,
        textContentColor = Cvs.White,
        title = { Text(strings.changePassword, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CvsTextField(old, { old = it }, strings.currentPassword, password = true)
                CvsTextField(new, { new = it }, strings.newPassword, password = true)
                CvsTextField(confirm, { confirm = it }, strings.confirmPassword, password = true)
                if (error != null) {
                    Text(error!!, color = Cvs.Danger, fontSize = 11.sp)
                }
                InfoText(strings.minPassword)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val result = onSave(old, new, confirm)
                if (result != null) error = result
            }) {
                Text(strings.save, color = Cvs.Mint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = Cvs.TextDim)
            }
        }
    )
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
