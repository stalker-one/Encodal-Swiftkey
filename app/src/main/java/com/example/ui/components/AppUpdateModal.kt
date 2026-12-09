package com.example.ui.components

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
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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

@Composable
fun AppUpdateModal(
    configuredRepoSlug: String,
    updateState: UpdateCheckUiState,
    onSaveAndCheckRepo: (String) -> Unit,
    onDismiss: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    var repoInput by remember(configuredRepoSlug) { mutableStateOf(configuredRepoSlug) }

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

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = {
                                                    val res = GitHubReleaseUpdater.downloadApkDirectly(
                                                        context = context,
                                                        apkUrl = release.apkDownloadUrl,
                                                        apkFileName = assetTitle
                                                    )
                                                    if (res.isSuccess) {
                                                        onShowSnackbar("Downloading $assetTitle in notification bar")
                                                    } else {
                                                        GitHubReleaseUpdater.openExternalReleaseUrl(context, release.apkDownloadUrl)
                                                    }
                                                },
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
                                                Text("Download APK", fontSize = 12.sp, maxLines = 1)
                                            }

                                              OutlinedButton(
                                                  onClick = {
                                                      GitHubReleaseUpdater.openExternalReleaseUrl(context, release.htmlUrl)
                                                  },
                                                  modifier = Modifier
                                                      .weight(0.9f)
                                                      .testTag("update_modal_open_release_btn")
                                              ) {
                                                  Icon(
                                                      imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                      contentDescription = null,
                                                      modifier = Modifier.size(16.dp)
                                                  )
                                                  Spacer(Modifier.width(6.dp))
                                                  Text("GitHub", fontSize = 12.sp, maxLines = 1)
                                              }
                                          }
                                          Text(
                                              text = "Tip: If Android shows \"package conflicts\" or \"package appears to be invalid\", uninstall any older test build once (differently signed or higher version code), then install this APK fresh from Downloads.",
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
