package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutFromGoogle
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.ui.CloudSyncViewModel
import com.example.ui.SwiftKeyViewModel
import com.example.ui.components.AppUpdateModal
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LanguagesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.EncodalSwiftKeyTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class SwiftKeyDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Keyboard", Icons.Filled.Keyboard, Icons.Outlined.Keyboard),
    AI("ai", "Copilot", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    THEMES("themes", "Themes", Icons.Filled.Palette, Icons.Outlined.Palette),
    LANGUAGES("languages", "Languages", Icons.Filled.Language, Icons.Outlined.Language),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_UPDATE_MODAL = "open_update_modal"
        const val EXTRA_OPEN_OCR = "open_ocr"
    }

    private var launchTabState = mutableStateOf<String?>(null)
    private var launchSectionState = mutableStateOf<String?>(null)
    private var launchUpdateModalState = mutableStateOf(false)
    private var launchOcrState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        consumeLaunchIntent(intent)

        setContent {
            AppContent(
                initialRoute = launchTabState.value,
                initialSection = launchSectionState.value,
                openUpdateModalOnLaunch = launchUpdateModalState.value,
                onConsumeUpdateModalLaunch = { launchUpdateModalState.value = false },
                openOcrOnLaunch = launchOcrState.value,
                onConsumeOcrLaunch = { launchOcrState.value = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        consumeLaunchIntent(intent)
    }

    private fun consumeLaunchIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra("open_tab")?.let { launchTabState.value = it }
        intent.getStringExtra("open_section")?.let { launchSectionState.value = it }
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATE_MODAL, false)) {
            launchUpdateModalState.value = true
            intent.removeExtra(EXTRA_OPEN_UPDATE_MODAL)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_OCR, false)) {
            launchOcrState.value = true
            launchTabState.value = SwiftKeyDest.HOME.route
            intent.removeExtra(EXTRA_OPEN_OCR)
        }
    }
}

@Composable
private fun AppContent(
    initialRoute: String?,
    initialSection: String?,
    openUpdateModalOnLaunch: Boolean = false,
    onConsumeUpdateModalLaunch: () -> Unit = {},
    openOcrOnLaunch: Boolean = false,
    onConsumeOcrLaunch: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) {
        KeyboardPreferencesRepository(context.applicationContext)
    }
    val localPrefs by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = null)
    EncodalSwiftKeyTheme(dynamicColor = localPrefs?.dynamicColorEnabled == true) {
    val firebaseAuth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
        }.getOrNull()
    }
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    if (firebaseAuth == null) {
        val swiftKeyViewModel: SwiftKeyViewModel = viewModel()
        EncodalSwiftKeyApp(
            initialRoute = initialRoute,
            initialSection = initialSection,
            openUpdateModalOnLaunch = openUpdateModalOnLaunch,
            onConsumeUpdateModalLaunch = onConsumeUpdateModalLaunch,
            openOcrOnLaunch = openOcrOnLaunch,
            onConsumeOcrLaunch = onConsumeOcrLaunch,
            currentUser = null,
            isFirebaseAvailable = false,
            viewModel = swiftKeyViewModel,
            cloudSyncViewModel = null,
            onSignOut = {},
            onRequestSignIn = {}
        )
        return@EncodalSwiftKeyTheme
    }

    val authFlow = remember(firebaseAuth) { firebaseAuth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(
        initialValue = runCatching { firebaseAuth.currentUser }.getOrNull()
    )
    var autoSignInChecked by remember {
        mutableStateOf(runCatching { firebaseAuth.currentUser != null }.getOrDefault(false))
    }

    LaunchedEffect(firebaseAuth, localPrefs?.guestModeEnabled) {
        if (currentUser == null && localPrefs?.guestModeEnabled != true && credentialManager != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { autoSignInChecked = true },
                onUnauthenticated = { autoSignInChecked = true },
                scope = scope
            )
        } else {
            autoSignInChecked = true
        }
    }

    LaunchedEffect(currentUser) {
        if (currentUser != null && localPrefs?.guestModeEnabled == true) {
            prefsRepo.setGuestMode(false)
        }
    }

    val signedInUser = currentUser
    val isGuestMode = localPrefs?.guestModeEnabled == true

    if (signedInUser == null && !isGuestMode) {
        if (!autoSignInChecked || localPrefs == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            AuthScreen(
                onAuthSuccess = { autoSignInChecked = true },
                onContinueAsGuest = {
                    scope.launch { prefsRepo.setGuestMode(true) }
                }
            )
        }
    } else if (signedInUser == null) {
        val swiftKeyViewModel: SwiftKeyViewModel = viewModel()
        EncodalSwiftKeyApp(
            initialRoute = initialRoute,
            initialSection = initialSection,
            openUpdateModalOnLaunch = openUpdateModalOnLaunch,
            onConsumeUpdateModalLaunch = onConsumeUpdateModalLaunch,
            openOcrOnLaunch = openOcrOnLaunch,
            onConsumeOcrLaunch = onConsumeOcrLaunch,
            currentUser = null,
            isFirebaseAvailable = true,
            viewModel = swiftKeyViewModel,
            cloudSyncViewModel = null,
            onSignOut = {},
            onRequestSignIn = {
                scope.launch { prefsRepo.setGuestMode(false) }
            }
        )
    } else {
        key(signedInUser.uid) {
            val swiftKeyViewModel: SwiftKeyViewModel = viewModel()
            val cloudSyncViewModel: CloudSyncViewModel = viewModel(
                key = signedInUser.uid,
                factory = CloudSyncViewModel.provideFactory(signedInUser.uid)
            )
            EncodalSwiftKeyApp(
                initialRoute = initialRoute,
                initialSection = initialSection,
                openUpdateModalOnLaunch = openUpdateModalOnLaunch,
                onConsumeUpdateModalLaunch = onConsumeUpdateModalLaunch,
                openOcrOnLaunch = openOcrOnLaunch,
                onConsumeOcrLaunch = onConsumeOcrLaunch,
                currentUser = signedInUser,
                isFirebaseAvailable = true,
                viewModel = swiftKeyViewModel,
                cloudSyncViewModel = cloudSyncViewModel,
                onSignOut = {
                    if (credentialManager != null) {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    } else {
                        runCatching { firebaseAuth.signOut() }
                    }
                },
                onRequestSignIn = {}
            )
        }
    }
    }
}

@Composable
private fun EncodalSwiftKeyApp(
    initialRoute: String?,
    initialSection: String?,
    openUpdateModalOnLaunch: Boolean = false,
    onConsumeUpdateModalLaunch: () -> Unit = {},
    openOcrOnLaunch: Boolean = false,
    onConsumeOcrLaunch: () -> Unit = {},
    currentUser: FirebaseUser?,
    isFirebaseAvailable: Boolean,
    viewModel: SwiftKeyViewModel,
    cloudSyncViewModel: CloudSyncViewModel?,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: SwiftKeyDest.HOME.route
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val showUpdateModal by viewModel.showUpdateModal.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val apkDownloadState by viewModel.apkDownloadState.collectAsStateWithLifecycle()
    var launchHomeInResizeMode by remember { mutableStateOf(false) }
    var pendingSettingsSection by remember { mutableStateOf(initialSection) }

    LaunchedEffect(openUpdateModalOnLaunch) {
        if (openUpdateModalOnLaunch) {
            viewModel.openUpdateModal()
            onConsumeUpdateModalLaunch()
        }
    }
    LaunchedEffect(initialRoute) {
        if (initialRoute in SwiftKeyDest.entries.map { it.route } && initialRoute != null && currentRoute != initialRoute) {
            navController.navigate(initialRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    LaunchedEffect(initialSection) {
        if (!initialSection.isNullOrBlank()) {
            pendingSettingsSection = initialSection
        }
    }

    // Restore the account snapshot once when this signed-in app instance is created.
    // The ViewModel waits for Firestore's first account-scoped snapshot before applying it.
    LaunchedEffect(currentUser?.uid, cloudSyncViewModel) {
        if (currentUser != null && cloudSyncViewModel != null) {
            cloudSyncViewModel.restoreCloudToLocal()
        }
    }

    val accountLabel = currentUser?.email?.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: "Guest"

    val startRoute = if (initialRoute in SwiftKeyDest.entries.map { it.route }) {
        initialRoute!!
    } else {
        SwiftKeyDest.HOME.route
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        SwiftKeyDest.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavRail) {
                    NavigationRail {
                        SwiftKeyDest.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute
                    ) {
                        composable(SwiftKeyDest.HOME.route) {
                            HomeScreen(
                                viewModel = viewModel,
                                userAccountLabel = accountLabel,
                                startInResizeMode = launchHomeInResizeMode,
                                onConsumeStartResizeMode = { launchHomeInResizeMode = false },
                                openOcrOnStart = openOcrOnLaunch,
                                onConsumeOpenOcr = onConsumeOcrLaunch,
                                onNavigateToThemes = { navigateTo(SwiftKeyDest.THEMES.route) },
                                onNavigateToSettings = { navigateTo(SwiftKeyDest.SETTINGS.route) },
                                onNavigateToClipboardSettings = {
                                    pendingSettingsSection = "clipboard"
                                    navigateTo(SwiftKeyDest.SETTINGS.route)
                                },
                                onNavigateToAiStudio = { navigateTo(SwiftKeyDest.AI.route) },
                                onNavigateToLanguages = { navigateTo(SwiftKeyDest.LANGUAGES.route) },
                                onOpenUpdateModal = viewModel::openUpdateModal,
                                onShowSnackbar = ::showMessage
                            )
                        }
                        composable(SwiftKeyDest.AI.route) {
                            AiStudioScreen(
                                viewModel = viewModel,
                                onInsertToSandboxAndGoHome = { text ->
                                    viewModel.pasteToSandbox(text)
                                    navigateTo(SwiftKeyDest.HOME.route)
                                    showMessage("Inserted into Keyboard Playground")
                                },
                                onShowSnackbar = ::showMessage
                            )
                        }
                        composable(SwiftKeyDest.THEMES.route) {
                            ThemesScreen(
                                viewModel = viewModel,
                                onShowSnackbar = ::showMessage
                            )
                        }
                        composable(SwiftKeyDest.LANGUAGES.route) {
                            LanguagesScreen(
                                viewModel = viewModel,
                                onShowSnackbar = ::showMessage
                            )
                        }
                        composable(SwiftKeyDest.SETTINGS.route) {
                            SettingsScreen(
                                viewModel = viewModel,
                                cloudSyncViewModel = cloudSyncViewModel,
                                isFirebaseAvailable = isFirebaseAvailable,
                                userDisplayName = currentUser?.displayName,
                                userEmail = currentUser?.email,
                                onSignOut = onSignOut,
                                onRequestSignIn = onRequestSignIn,
                                onNavigateToThemes = { navigateTo(SwiftKeyDest.THEMES.route) },
                                onNavigateToLanguages = { navigateTo(SwiftKeyDest.LANGUAGES.route) },
                                onNavigateToPlayground = { startResize ->
                                    if (startResize) launchHomeInResizeMode = true
                                    navigateTo(SwiftKeyDest.HOME.route)
                                },
                                onOpenUpdateModal = viewModel::openUpdateModal,
                                onShowSnackbar = ::showMessage,
                                initialSection = pendingSettingsSection,
                                onConsumeInitialSection = { pendingSettingsSection = null }
                            )
                        }
                    }
                }
            }
        }

        if (showUpdateModal) {
            AppUpdateModal(
                configuredRepoSlug = prefs.githubRepoSlug,
                updateState = updateCheckState,
                apkDownloadState = apkDownloadState,
                onSaveAndCheckRepo = viewModel::checkForGitHubUpdate,
                onStartInAppDownload = { release -> viewModel.startInAppApkDownload(release, forceRedownload = false) },
                onCancelDownload = viewModel::cancelInAppApkDownload,
                onInstallDownloadedApk = viewModel::installDownloadedApk,
                onRedownloadApk = { release -> viewModel.startInAppApkDownload(release, forceRedownload = true) },
                onResumeCheckInstallPermission = viewModel::onResumeCheckInstallPermission,
                autoCheckUpdatesEnabled = prefs.autoCheckUpdatesEnabled,
                onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdatesEnabled,
                updateNotificationsEnabled = prefs.updateNotificationsEnabled,
                onToggleUpdateNotifications = viewModel::setUpdateNotificationsEnabled,
                onDismiss = viewModel::dismissUpdateModal,
                onShowSnackbar = ::showMessage
            )
        }
    }
}
