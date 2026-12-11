package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.VoiceAiService
import com.example.audio.AudioEngine
import com.example.data.model.ExportAudioFormat
import com.example.data.repository.StudioRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.notifications.AndroidProcessNotifier
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.components.ExportAndTrimBottomSheet
import com.example.ui.components.ProcessNotificationBanner
import com.example.ui.components.ThemePickerBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DuetStudioScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SongStudioScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.screens.VoiceLabScreen
import com.example.ui.theme.StudioThemeOption
import com.example.ui.theme.ThemePreferences
import com.example.ui.theme.VoxStudioTheme
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_STUDIO = "studio_home"
private const val ROUTE_SONG_STUDIO = "song_studio"
private const val ROUTE_DUET_STUDIO = "duet_studio"
private const val ROUTE_VOICE_LAB = "voice_lab"
private const val ROUTE_LIBRARY = "library"

private data class StudioDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val studioDestinations = listOf(
    StudioDestination(
        route = ROUTE_STUDIO,
        label = "VO",
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_studio"
    ),
    StudioDestination(
        route = ROUTE_SONG_STUDIO,
        label = "Lagu AI",
        selectedIcon = Icons.Filled.MusicNote,
        unselectedIcon = Icons.Outlined.MusicNote,
        testTag = "nav_song_studio"
    ),
    StudioDestination(
        route = ROUTE_DUET_STUDIO,
        label = "Duet",
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_duet"
    ),
    StudioDestination(
        route = ROUTE_VOICE_LAB,
        label = "Kloning",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_voice_lab"
    ),
    StudioDestination(
        route = ROUTE_LIBRARY,
        label = "Riwayat",
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "nav_library"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and render Compose UI
        enableEdgeToEdge()
        setContent {
            val scope = rememberCoroutineScope()
            val selectedTheme by ThemePreferences.observeSelectedTheme(applicationContext)
                .collectAsStateWithLifecycle(initialValue = StudioThemeOption.MIDNIGHT_DESK)

            VoxStudioTheme(selectedTheme = selectedTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent(
                        selectedTheme = selectedTheme,
                        onSelectTheme = { option ->
                            scope.launch {
                                ThemePreferences.saveSelectedTheme(applicationContext, option)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AppContent(
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            VoxStudioShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme
            )
        }
    }
}

@Composable
private fun VoxStudioShell(
    currentUserId: String,
    userEmail: String,
    selectedTheme: StudioThemeOption,
    onSelectTheme: (StudioThemeOption) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showThemePicker by remember { mutableStateOf(false) }

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(
                    repository = StudioRepository(db),
                    voiceAiService = VoiceAiService(),
                    audioEngine = AudioEngine(app.applicationContext),
                    currentUserId = currentUserId,
                    processNotifier = AndroidProcessNotifier(app.applicationContext)
                )
            }
        }
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_STUDIO
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val trimExportTarget by viewModel.trimExportTarget.collectAsStateWithLifecycle()
    val isTrimOrExportBusy by viewModel.isTrimOrExportBusy.collectAsStateWithLifecycle()
    val processNotification by viewModel.processNotification.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    var hasPromptedNotifPermission by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed smoothly whether granted or denied; in-app process banner always works.
    }

    val confirmAndProceed: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPromptedNotifPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                hasPromptedNotifPermission = true
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.confirmPendingAction()
    }

    var pendingExportSourceFile by remember { mutableStateOf<String?>(null) }
    var pendingExportFormat by remember { mutableStateOf(ExportAudioFormat.WAV) }
    val safExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri ->
        val src = pendingExportSourceFile
        val fmt = pendingExportFormat
        pendingExportSourceFile = null
        if (uri != null && src != null) {
            viewModel.saveAudioToChosenUri(src, uri, format = fmt)
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val density = LocalDensity.current
    var containerWidthPx by remember { mutableIntStateOf(0) }
    val useNavigationRail = remember(containerWidthPx, density) {
        containerWidthPx > 0 && with(density) { containerWidthPx.toDp() >= 600.dp }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (containerWidthPx != size.width) {
                    containerWidthPx = size.width
                }
            }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 8.dp
                    ) {
                        studioDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        studioDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_STUDIO,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_STUDIO) {
                            StudioHomeScreen(
                                viewModel = viewModel,
                                onNavigateToVoiceLab = { navigateToRoute(ROUTE_VOICE_LAB) },
                                onOpenThemePicker = { showThemePicker = true }
                            )
                        }
                        composable(ROUTE_SONG_STUDIO) {
                            SongStudioScreen(
                                viewModel = viewModel,
                                onOpenThemePicker = { showThemePicker = true }
                            )
                        }
                        composable(ROUTE_DUET_STUDIO) {
                            DuetStudioScreen(
                                viewModel = viewModel,
                                onOpenThemePicker = { showThemePicker = true }
                            )
                        }
                        composable(ROUTE_VOICE_LAB) {
                            VoiceLabScreen(
                                viewModel = viewModel,
                                onUseClonedVoiceInStudio = { navigateToRoute(ROUTE_STUDIO) }
                            )
                        }
                        composable(ROUTE_LIBRARY) {
                            LibraryScreen(
                                viewModel = viewModel,
                                userEmail = userEmail,
                                selectedTheme = selectedTheme,
                                onSelectTheme = onSelectTheme,
                                onSignOutClick = {
                                    viewModel.requestConfirmation(
                                        title = "Keluar dari Akun?",
                                        question = "Apakah kamu yakin ingin keluar dari sesi VoxStudio ($userEmail)?",
                                        detailChip = userEmail.ifBlank { null },
                                        confirmLabel = "Ya, Keluar",
                                        isDestructive = true
                                    ) {
                                        viewModel.audioEngine.stopPlayback()
                                        signOutUser(credentialManager, scope)
                                    }
                                },
                                onOpenInVoStudio = { navigateToRoute(ROUTE_STUDIO) },
                                onOpenInSongStudio = { navigateToRoute(ROUTE_SONG_STUDIO) },
                                onOpenInDuetStudio = { navigateToRoute(ROUTE_DUET_STUDIO) }
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = processNotification != null,
                        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .widthIn(max = 560.dp)
                    ) {
                        processNotification?.let { notif ->
                            ProcessNotificationBanner(
                                state = notif,
                                onDismiss = { viewModel.dismissProcessNotification() }
                            )
                        }
                    }
                }
            }
        }

        if (showThemePicker) {
            ThemePickerBottomSheet(
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme,
                onDismiss = { showThemePicker = false }
            )
        }

        trimExportTarget?.let { target ->
            ExportAndTrimBottomSheet(
                target = target,
                isBusy = isTrimOrExportBusy,
                onApplyTrim = { startMs, endMs ->
                    viewModel.requestConfirmation(
                        title = "Terapkan Pemotongan Audio?",
                        question = "Potong '${target.title}' sesuai rentang yang dipilih? Audio lokal akan diperbarui dengan durasi baru.",
                        detailChip = "Rentang potong siap diterapkan",
                        confirmLabel = "Ya, Potong"
                    ) {
                        viewModel.applyTrimToAudio(startMs, endMs)
                    }
                },
                onExportDownload = { format ->
                    viewModel.requestConfirmation(
                        title = "Unduh Audio ${format.name}?",
                        question = "Simpan '${target.title}' dalam format ${format.label} ke penyimpanan perangkat?",
                        detailChip = format.label,
                        confirmLabel = "Ya, Unduh"
                    ) {
                        viewModel.exportAudioWithFormat(
                            fileName = target.fileName,
                            title = target.title,
                            format = format
                        ) { suggestedName ->
                            pendingExportSourceFile = target.fileName
                            pendingExportFormat = format
                            safExportLauncher.launch(suggestedName)
                        }
                    }
                },
                onExportShare = { format ->
                    viewModel.requestConfirmation(
                        title = "Bagikan Audio ${format.name}?",
                        question = "Siapkan '${target.title}' (${format.name}) untuk dibagikan ke aplikasi lain?",
                        detailChip = format.label,
                        confirmLabel = "Ya, Bagikan"
                    ) {
                        viewModel.shareAudioWithFormat(
                            fileName = target.fileName,
                            title = target.title,
                            format = format
                        ) { shareIntent ->
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Bagikan ${target.title} (${format.name})")
                            )
                        }
                    }
                },
                onDismiss = { viewModel.closeTrimAndExportSheet() }
            )
        }

        pendingConfirmation?.let { request ->
            ActionConfirmationDialog(
                request = request,
                onConfirm = confirmAndProceed,
                onDismiss = { viewModel.dismissPendingConfirmation() }
            )
        }
    }
}
