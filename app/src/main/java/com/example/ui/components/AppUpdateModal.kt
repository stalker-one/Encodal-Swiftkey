package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyCyan
import com.example.ui.theme.SwiftKeyMidnight
import com.example.update.GitHubReleaseUpdater
import com.example.update.ReleaseUpdateInfo

sealed interface UpdateCheckUiState {
    data object Idle : UpdateCheckUiState
    data object Checking : UpdateCheckUiState
    data class Available(val release: ReleaseUpdateInfo) : UpdateCheckUiState
    data class Error(val message: String) : UpdateCheckUiState
}

sealed interface ApkDownloadUiState {
    data object Idle : ApkDownloadUiState
    data class Downloading(
        val fileName: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long = 0L
    ) : ApkDownloadUiState {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class ReadyToInstall(
        val fileName: String,
        val filePath: String,
        val sizeBytes: Long,
        val isMatchingPackage: Boolean = true,
        val archivePackageName: String? = null,
        val archiveVersionName: String? = null
    ) : ApkDownloadUiState
    data class NeedsInstallPermission(
        val fileName: String,
        val filePath: String
    ) : ApkDownloadUiState
    data class Error(val message: String) : ApkDownloadUiState
}

@Composable
fun AppUpdateModal(
    configuredRepoSlug: String,
    updateState: UpdateCheckUiState,
    apkDownloadState: ApkDownloadUiState = ApkDownloadUiState.Idle,
    onSaveAndCheckRepo: (String) -> Unit,
    onStartInAppDownload: (ReleaseUpdateInfo) -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onInstallDownloadedApk: (String) -> Unit = {},
    onRedownloadApk: (ReleaseUpdateInfo) -> Unit = {},
    onResumeCheckInstallPermission: () -> Unit = {},
    autoCheckUpdatesEnabled: Boolean = true,
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    updateNotificationsEnabled: Boolean = true,
    onToggleUpdateNotifications: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var repoInput by remember(configuredRepoSlug) { mutableStateOf(configuredRepoSlug) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleUpdateNotifications(granted)
        onShowSnackbar(
            if (granted) "Update notifications enabled"
            else "Notifications denied — checks will stay silent inside the app"
        )
    }

    DisposableEffect(lifecycleOwner, apkDownloadState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && apkDownloadState is ApkDownloadUiState.NeedsInstallPermission) {
                onResumeCheckInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(SwiftKeyMidnight, SwiftKeyCobalt)))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SwiftKeyCyan.copy(alpha = 0.22f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.NewReleases,
                                contentDescription = null,
                                tint = SwiftKeyCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "What's New & Releases",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Installed Version v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_modal_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close modal",
                                tint = Color.White
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    // GitHub Releases Lookup & Direct APK Download Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "GitHub Release & APK Download",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            OutlinedTextField(
                                value = repoInput,
                                onValueChange = { repoInput = it },
                                label = { Text("GitHub Repository (owner/repo)") },
                                placeholder = { Text("e.g. myname/encodal-swiftkey") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_modal_repo_input")
                            )

                            Button(
                                onClick = { onSaveAndCheckRepo(repoInput) },
                                enabled = repoInput.isNotBlank() && updateState !is UpdateCheckUiState.Checking,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_modal_check_btn")
                            ) {
                                if (updateState is UpdateCheckUiState.Checking) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Checking GitHub Releases...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Check for Updates")
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-check every 8 hours",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Checks GitHub Releases in the background via WorkManager",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoCheckUpdatesEnabled,
                                    onCheckedChange = onToggleAutoCheckUpdates,
                                    modifier = Modifier.testTag("update_modal_auto_check_switch")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Update notifications",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Alert when a newer compatible APK is published",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = updateNotificationsEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !com.example.update.UpdateCheckScheduler.canPostNotifications(context)
                                        ) {
                                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onToggleUpdateNotifications(enable)
                                        }
                                    },
                                    modifier = Modifier.testTag("update_modal_notifications_switch")
                                )
                            }

                            when (updateState) {
                                is UpdateCheckUiState.Idle -> {
                                    Text(
                                        text = "Link your GitHub repository to check the latest tagged APK release and read remote What's New notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                is UpdateCheckUiState.Checking -> Unit

                                is UpdateCheckUiState.Error -> {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = updateState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                is UpdateCheckUiState.Available -> {
                                    val release = updateState.release
                                    HorizontalDivider()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = if (release.isNewerThanCurrent) {
                                                Icons.Default.NewReleases
                                            } else {
                                                Icons.Default.CheckCircle
                                            },
                                            contentDescription = null,
                                            tint = if (release.isNewerThanCurrent) SwiftKeyCobalt else AccentEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (release.isNewerThanCurrent) {
                                                    "Update Available: ${release.tagName}"
                                                } else {
                                                    "Latest Release (${release.tagName}) Installed"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (release.publishedDate.isNotBlank()) {
                                                Text(
                                                    text = "Published ${release.publishedDate}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Release What's New notes from GitHub
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "Release Notes (${release.title})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = release.whatsNewBody,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    if (!release.apkDownloadUrl.isNullOrBlank()) {
                                        val sizeStr = GitHubReleaseUpdater.formatFileSizeMb(release.apkSizeBytes)
                                        val assetTitle = release.apkAssetName ?: "release.apk"
                                        Text(
                                            text = if (sizeStr.isNotBlank()) {
                                                "APK Package: $assetTitle ($sizeStr)"
                                            } else {
                                                "APK Package: $assetTitle"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        when (val dlState = apkDownloadState) {
                                            is ApkDownloadUiState.Idle -> {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Button(
                                                        onClick = { onStartInAppDownload(release) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SwiftKeyCobalt),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("update_modal_download_apk_btn")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CloudDownload,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Download Update", fontSize = 12.sp, maxLines = 1)
                                                    }

                                                    OutlinedButton(
                                                        onClick = {
                                                            GitHubReleaseUpdater.openExternalReleaseUrl(context, release.htmlUrl)
                                                        },
                                                        modifier = Modifier
                                                            .weight(0.75f)
                                                            .testTag("update_modal_open_release_btn")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Notes", fontSize = 12.sp, maxLines = 1)
                                                    }
                                                }
                                            }

                                            is ApkDownloadUiState.Downloading -> {
                                                val progress = dlState.progressFraction
                                                val downMb = GitHubReleaseUpdater.formatFileSizeMb(dlState.bytesDownloaded).ifBlank { "0.0 MB" }
                                                val totalMb = GitHubReleaseUpdater.formatFileSizeMb(dlState.totalBytes)
                                                val speedLabel = GitHubReleaseUpdater.formatSpeedMbps(dlState.speedBytesPerSec)
                                                val percentText = if (progress != null) " (${(progress * 100).toInt()}%)" else ""

                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = SwiftKeyCobalt.copy(alpha = 0.08f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("update_modal_download_progress_card")
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.padding(12.dp)
                                                    ) {
                                                        Row(
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = "Downloading inside app$percentText",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = SwiftKeyCobalt
                                                            )
                                                            Text(
                                                                text = buildString {
                                                                    append(if (totalMb.isNotBlank()) "$downMb / $totalMb" else downMb)
                                                                    if (speedLabel.isNotBlank()) append(" • $speedLabel")
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.testTag("update_modal_download_speed_text")
                                                            )
                                                        }
                                                        if (progress != null) {
                                                            LinearProgressIndicator(
                                                                progress = { progress },
                                                                color = SwiftKeyCobalt,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        } else {
                                                            LinearProgressIndicator(
                                                                color = SwiftKeyCobalt,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        }
                                                        OutlinedButton(
                                                            onClick = onCancelDownload,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("update_modal_cancel_download_btn")
                                                        ) {
                                                            Text("Cancel Download", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            is ApkDownloadUiState.ReadyToInstall -> {
                                                val downloadedMb = GitHubReleaseUpdater.formatFileSizeMb(dlState.sizeBytes)
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (dlState.isMatchingPackage) {
                                                        AccentEmerald.copy(alpha = 0.10f)
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("update_modal_ready_card")
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.padding(12.dp)
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(
                                                                imageVector = if (dlState.isMatchingPackage) Icons.Default.CheckCircle else Icons.Default.Security,
                                                                contentDescription = null,
                                                                tint = if (dlState.isMatchingPackage) AccentEmerald else MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = if (dlState.isMatchingPackage) {
                                                                        "Ready to install${dlState.archiveVersionName?.let { " v$it" }.orEmpty()}"
                                                                    } else {
                                                                        "Package mismatch detected"
                                                                    },
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (dlState.isMatchingPackage) {
                                                                        AccentEmerald
                                                                    } else {
                                                                        MaterialTheme.colorScheme.onErrorContainer
                                                                    }
                                                                )
                                                                Text(
                                                                    text = if (dlState.isMatchingPackage) {
                                                                        listOf("Verified for Encodal SwiftKey", downloadedMb)
                                                                            .filter { it.isNotBlank() }
                                                                            .joinToString(" • ")
                                                                    } else {
                                                                        "Expected Encodal SwiftKey, got ${dlState.archivePackageName ?: "unknown app"}"
                                                                    },
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = if (dlState.isMatchingPackage) {
                                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                                    } else {
                                                                        MaterialTheme.colorScheme.onErrorContainer
                                                                    }
                                                                )
                                                            }
                                                        }

                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Button(
                                                                onClick = { onInstallDownloadedApk(dlState.filePath) },
                                                                enabled = dlState.isMatchingPackage,
                                                                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .testTag("update_modal_install_apk_btn")
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.InstallMobile,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Spacer(Modifier.width(6.dp))
                                                                Text("Install Update", fontSize = 12.sp, maxLines = 1)
                                                            }
                                                            TextButton(
                                                                onClick = { onRedownloadApk(release) },
                                                                modifier = Modifier.testTag("update_modal_redownload_btn")
                                                            ) {
                                                                Text("Re-download", fontSize = 12.sp)
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            is ApkDownloadUiState.NeedsInstallPermission -> {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("update_modal_permission_card")
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.padding(12.dp)
                                                    ) {
                                                        Text(
                                                            text = "Allow once to install from Encodal SwiftKey",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                        Text(
                                                            text = "Android requires enabling \"Install unknown apps\" for this app so the downloaded update can install right from here.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                                        )
                                                        Button(
                                                            onClick = {
                                                                GitHubReleaseUpdater.openInstallUnknownAppsSettings(context)
                                                                onShowSnackbar("Enable Install unknown apps, then return here to install")
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = SwiftKeyCobalt),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("update_modal_allow_install_btn")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Security,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Allow & Install", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            is ApkDownloadUiState.Error -> {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("update_modal_download_error_card")
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.padding(12.dp)
                                                    ) {
                                                        Text(
                                                            text = dlState.message,
                                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        Button(
                                                            onClick = { onStartInAppDownload(release) },
                                                            colors = ButtonDefaults.buttonColors(containerColor = SwiftKeyCobalt),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("update_modal_retry_download_btn")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Refresh,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Retry In-App Download", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Text(
                                            text = "Downloads and verifies directly inside Encodal SwiftKey (no browser or external downloader required). If Android reports a signature conflict with an older test build, uninstall the old test build once and reinstall.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else if (release.htmlUrl.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                GitHubReleaseUpdater.openExternalReleaseUrl(context, release.htmlUrl)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("View Release on GitHub")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Built-in What's New Changelog for Installed Version
                    Text(
                        text = "What's New in Encodal SwiftKey v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium
                    )

                    GitHubReleaseUpdater.builtInWhatsNew.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = SwiftKeyCobalt,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
