package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.applyCustomDebugToken
import com.example.ai.ensureAppCheckConfigured
import com.example.ai.getAppCheckDiagnostics
import com.example.auth.onGoogleSignInClicked
import com.example.data.remote.CloudLearnedWord
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.SwiftKeyCobalt
import com.example.ui.theme.SwiftKeyIndigo

@Composable
internal fun AccountAndSyncSubScreen(
    cloudSyncViewModel: CloudSyncViewModel?,
    isFirebaseAvailable: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var diagnosticsTick by remember { mutableIntStateOf(0) }
    val diagnostics = remember(context, diagnosticsTick) {
        getAppCheckDiagnostics(context)
    }
    var showTokenDialog by remember { mutableStateOf(false) }
    var customTokenInput by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    SettingsBackdropContainer {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            ModernSubScreenTopBar(
                title = "Account & Cloud Sync",
                subtitle = "Google backup & AI Copilot attestation",
                onBack = onBack
            )

            SettingsCategoryHeader(
                title = "Account & Backup",
                badge = if (cloudSyncViewModel != null) "Signed In" else "Guest Mode"
            )

            if (cloudSyncViewModel == null) {
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) {
                    runCatching { CredentialManager.create(context) }.getOrNull()
                }
                var signInLoading by remember { mutableStateOf(false) }
                var signInError by remember { mutableStateOf<String?>(null) }

                SettingsGroupSurface {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SwiftKeyCobalt.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Guest account",
                                    tint = SwiftKeyCobalt,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFirebaseAvailable) "Guest Mode Active" else "Local Mode Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "700+ languages, themes & local clips work offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = if (isFirebaseAvailable) {
                                "Sign in with Google to synchronize your learned vocabulary, pinned clipboard items, and keyboard theme preferences across devices."
                            } else {
                                "Google Sign-In and Cloud Sync require Firebase configuration in this build. All on-device keyboard features remain active."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!signInError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = signInError.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (isFirebaseAvailable) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val cm = credentialManager
                                        if (cm == null) {
                                            onRequestSignIn()
                                            return@Button
                                        }
                                        signInLoading = true
                                        signInError = null
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = cm,
                                            onAuthSuccess = {
                                                signInLoading = false
                                                onShowSnackbar("Signed in with Google")
                                            },
                                            onAuthError = { err ->
                                                signInLoading = false
                                                signInError = err
                                            },
                                            scope = scope,
                                            onAuthCancelled = { signInLoading = false }
                                        )
                                    },
                                    enabled = !signInLoading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_guest_sign_in_btn")
                                ) {
                                    if (signInLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Signing in...", fontSize = 12.sp)
                                    } else {
                                        Text("Sign in with Google", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onRequestSignIn,
                                    enabled = !signInLoading,
                                    modifier = Modifier.testTag("settings_guest_auth_screen_btn")
                                ) {
                                    Text("Login Screen", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                val syncState by cloudSyncViewModel.syncState.collectAsStateWithLifecycle()
                val syncMessage by cloudSyncViewModel.syncMessage.collectAsStateWithLifecycle()
                val isSyncing by cloudSyncViewModel.isSyncing.collectAsStateWithLifecycle()

                LaunchedEffect(syncMessage) {
                    if (!syncMessage.isNullOrBlank()) {
                        onShowSnackbar(syncMessage.orEmpty())
                    }
                }

                SettingsGroupSurface {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(SwiftKeyCobalt.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Signed in account",
                                    tint = SwiftKeyCobalt
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Sign Out", fontSize = 12.sp)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        when (val state = syncState) {
                            is CloudUiState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Connecting to Firestore Cloud Sync...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            is CloudUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            is CloudUiState.Success -> {
                                val snapshot = state.data
                                var showCloudWords by remember { mutableStateOf(false) }
                                var showCloudClips by remember { mutableStateOf(false) }
                                val sortedCloudWords = remember(snapshot.cloudWords) {
                                    snapshot.cloudWords.sortedWith(
                                        compareByDescending<CloudLearnedWord> { it.frequency }
                                            .thenBy { it.word.lowercase() }
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (snapshot.profile != null) {
                                            "Cloud synced • Theme: ${snapshot.profile.activeThemeId} • ${snapshot.cloudWords.size} words • ${snapshot.cloudClips.size} clips"
                                        } else {
                                            "No cloud backup yet • ${snapshot.cloudWords.size} words • ${snapshot.cloudClips.size} clips"
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { cloudSyncViewModel.syncLocalToCloud() },
                                        enabled = !isSyncing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cloud_sync_push_btn")
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.CloudUpload,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync to Cloud", fontSize = 12.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { cloudSyncViewModel.restoreCloudToLocal() },
                                        enabled = !isSyncing && (snapshot.profile != null || snapshot.cloudWords.isNotEmpty() || snapshot.cloudClips.isNotEmpty()),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cloud_sync_restore_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore", fontSize = 12.sp, maxLines = 1)
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showCloudWords = !showCloudWords }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("cloud_words_toggle")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Synced Cloud Words (${sortedCloudWords.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (showCloudWords) "Tap to hide" else "Hidden • Tap to show",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showCloudWords) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (showCloudWords) "Hide synced cloud words" else "Show synced cloud words",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showCloudWords) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("cloud_words_list")
                                    ) {
                                        if (sortedCloudWords.isEmpty()) {
                                            Text(
                                                text = "No cloud words synced yet. Type words and tap Sync to Cloud.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            sortedCloudWords.forEach { cw ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "${cw.word} (${cw.languageCode})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "×${cw.frequency}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(end = 4.dp)
                                                    )
                                                    IconButton(
                                                        onClick = { cloudSyncViewModel.deleteCloudWord(cw.id) }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete cloud word",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showCloudClips = !showCloudClips }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("cloud_clips_toggle")
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Synced Cloud Clips (${snapshot.cloudClips.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (showCloudClips) "Tap to hide" else "Hidden • Tap to show",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showCloudClips) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (showCloudClips) "Hide synced cloud clips" else "Show synced cloud clips",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showCloudClips) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("cloud_clips_list")
                                    ) {
                                        if (snapshot.cloudClips.isEmpty()) {
                                            Text(
                                                text = "No cloud clips synced yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            snapshot.cloudClips.forEach { cc ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = if (cc.pinned) "📌 ${cc.text}" else cc.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    IconButton(
                                                        onClick = { cloudSyncViewModel.deleteCloudClip(cc.id) }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete cloud clip",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsCategoryHeader(
                title = "Copilot & AI Attestation",
                badge = diagnostics.modeLabel
            )

            val badgeColor = when {
                diagnostics.hasTrustedDebugToken -> AccentEmerald
                diagnostics.isConfigured -> AccentAmber
                else -> AccentCoral
            }

            SettingsGroupSurface(
                modifier = Modifier.testTag("settings_app_check_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsTonalIconBadge(
                            icon = Icons.Default.VerifiedUser,
                            tintColor = badgeColor
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase App Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (diagnostics.isDebugBuild) {
                                    "Debug Provider • Source: ${diagnostics.tokenSource}"
                                } else {
                                    "Release Provider • reCAPTCHA Enterprise"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = diagnostics.modeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = diagnostics.guidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!diagnostics.debugSecretPreview.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SwiftKeyIndigo.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, SwiftKeyIndigo.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = SwiftKeyIndigo,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = diagnostics.debugSecretPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (diagnostics.isDebugBuild) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!diagnostics.fullDebugSecret.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("App Check Debug Secret", diagnostics.fullDebugSecret)
                                        )
                                        onShowSnackbar("App Check debug secret copied")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_copy_debug_token_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Secret", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    customTokenInput = diagnostics.fullDebugSecret.orEmpty()
                                    showTokenDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_enter_debug_token_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Set Debug Token", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = {
                                ensureAppCheckConfigured(context, null)
                                diagnosticsTick++
                                onShowSnackbar("App Check attestation status refreshed")
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh Status", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showTokenDialog) {
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("Apply Firebase App Check Debug Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a registered debug token UUID from Firebase Console → App Check → Apps → Manage debug tokens to authorize Copilot AI on this build.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customTokenInput,
                        onValueChange = { customTokenInput = it },
                        label = { Text("Debug Token UUID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_debug_token_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val applied = applyCustomDebugToken(context, customTokenInput)
                        diagnosticsTick++
                        showTokenDialog = false
                        onShowSnackbar(
                            if (applied) {
                                "Debug token applied! Retry Copilot AI now."
                            } else {
                                "Enter a valid non-empty debug token."
                            }
                        )
                    },
                    modifier = Modifier.testTag("settings_apply_debug_token_btn")
                ) {
                    Text("Apply Token")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTokenDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
