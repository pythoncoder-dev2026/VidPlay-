package com.python.vidplay

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.python.vidplay.data.model.ThemeMode
import com.python.vidplay.player.PiPHelper
import com.python.vidplay.player.PlaybackService
import com.python.vidplay.ui.library.LibraryScreen
import com.python.vidplay.ui.library.LibraryViewModel
import com.python.vidplay.ui.player.PlayerScreen
import com.python.vidplay.ui.settings.SettingsScreen
import com.python.vidplay.ui.theme.VidPlayTheme
import com.python.vidplay.ui.vault.PrivateVaultScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

@Serializable
data object PlayerRoute

@Serializable
data object PrivateVaultRoute

@Serializable
data object SettingsRoute

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()

    private var boundService by mutableStateOf<PlaybackService?>(null)
    private var isServiceBound = false
    private var isInPipMode by mutableStateOf(false)
    private var isOnPlayerDestination by mutableStateOf(false)
    private var pendingNavigateToPlayer by mutableStateOf(false)

    private var showOverlayRationaleDialog by mutableStateOf(false)
    private var showOverlayDeniedDialog by mutableStateOf(false)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val localBinder = service as? PlaybackService.LocalBinder
            boundService = localBinder?.getService()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        syncPermissionState()
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        syncPermissionState()
        if (!hasMediaReadPermission()) {
            requestRequiredPermissions()
        }

        handleIncomingIntent(intent)

        setContent {
            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
            val prefs = libraryState.preferences
            val isDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            VidPlayTheme(
                themeMode = prefs.themeMode,
                useAdaptiveColor = prefs.useAdaptiveColor
            ) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                val trimState by libraryViewModel.videoTrimmer.state.collectAsStateWithLifecycle()
                val mp3State by libraryViewModel.audioConverter.state.collectAsStateWithLifecycle()
                val playbackState by PlaybackService.uiState.collectAsStateWithLifecycle()
                val coroutineScope = rememberCoroutineScope()

                val deviceSupportsPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                val pipAllowed = deviceSupportsPip && prefs.pipEnabled

                LaunchedEffect(currentRoute) {
                    isOnPlayerDestination = currentRoute?.contains("PlayerRoute") == true
                    if (currentRoute?.contains("LibraryRoute") == true) {
                        libraryViewModel.lockVault()
                    }
                }

                LaunchedEffect(playbackState.hasActiveSession) {
                    if (playbackState.hasActiveSession && !isServiceBound) {
                        bindPlaybackService()
                    }
                }

                // MediaStore consent launcher (Android 10+ rename / delete / vault delete-original)
                val consentLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    libraryViewModel.onConsentLauncherResult(result.resultCode == RESULT_OK)
                }

                LaunchedEffect(libraryState.pendingConsent) {
                    val pending = libraryState.pendingConsent ?: return@LaunchedEffect
                    runCatching {
                        consentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    }.onFailure {
                        libraryViewModel.onConsentLauncherResult(false)
                    }
                }

                // Floating Popup overlay permission launcher
                val overlayPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    if (Settings.canDrawOverlays(this@MainActivity)) {
                        val activeSvc = boundService ?: PlaybackService.activeService
                        if (activeSvc?.enterPopupPlayer() == true) {
                            if (currentRoute?.contains("PlayerRoute") == true) {
                                navController.popBackStack()
                            }
                        }
                    } else {
                        showOverlayDeniedDialog = true
                    }
                }

                val requestEnterPopupPlayer: () -> Unit = {
                    if (!prefs.popupPlayerEnabled) {
                        libraryViewModel.showStatusMessage("Floating popup player is turned off in Settings")
                    } else if (Settings.canDrawOverlays(this@MainActivity)) {
                        val activeSvc = boundService ?: PlaybackService.activeService
                        if (activeSvc?.enterPopupPlayer() == true) {
                            if (currentRoute?.contains("PlayerRoute") == true) {
                                navController.popBackStack()
                            }
                        }
                    } else {
                        showOverlayRationaleDialog = true
                    }
                }

                // Keep PiP parameters updated on Android 12+ (disabled in popup, audio-only, or when turned off in Settings)
                LaunchedEffect(
                    isOnPlayerDestination,
                    playbackState.isPlaying,
                    playbackState.currentItem?.isAudio,
                    playbackState.audioOnlyMode,
                    playbackState.isPopupMode,
                    playbackState.videoWidth,
                    playbackState.videoHeight,
                    pipAllowed
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && deviceSupportsPip) {
                        val shouldAutoEnter = pipAllowed &&
                            isOnPlayerDestination &&
                            playbackState.isPlaying &&
                            playbackState.currentItem?.isAudio == false &&
                            !playbackState.audioOnlyMode &&
                            !playbackState.isPopupMode
                        setPictureInPictureParams(
                            PiPHelper.buildParams(
                                context = this@MainActivity,
                                isPlaying = shouldAutoEnter,
                                videoWidth = playbackState.videoWidth,
                                videoHeight = playbackState.videoHeight
                            )
                        )
                    }
                }

                // Navigate to Player when playback starts from library, vault, or external intent
                LaunchedEffect(libraryState.openPlayerEventId) {
                    if (libraryState.openPlayerEventId > 0L &&
                        currentRoute?.contains("PlayerRoute") != true
                    ) {
                        navController.navigate(PlayerRoute) {
                            launchSingleTop = true
                        }
                    }
                }

                LaunchedEffect(pendingNavigateToPlayer) {
                    if (pendingNavigateToPlayer) {
                        pendingNavigateToPlayer = false
                        if (PlaybackService.uiState.value.hasActiveSession &&
                            currentRoute?.contains("PlayerRoute") != true
                        ) {
                            navController.navigate(PlayerRoute) {
                                launchSingleTop = true
                            }
                        }
                    }
                }

                val openFileLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        libraryViewModel.openExternalUri(uri)
                    }
                }

                val openSubtitleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        coroutineScope.launch {
                            val app = application as VidPlayApplication
                            val cached = app.mediaLibraryRepository.copySubtitleToCache(uri)
                            if (cached != null) {
                                (boundService ?: PlaybackService.activeService)
                                    ?.attachExternalSubtitle(cached)
                            }
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = LibraryRoute
                ) {
                    composable<LibraryRoute> {
                        LibraryScreen(
                            uiState = libraryState,
                            playbackState = playbackState,
                            trimState = trimState,
                            mp3State = mp3State,
                            onSelectTab = libraryViewModel::selectTab,
                            onOpenFolder = libraryViewModel::openFolder,
                            onCloseFolder = libraryViewModel::closeFolder,
                            onOpenPlaylist = libraryViewModel::openPlaylist,
                            onClosePlaylist = libraryViewModel::closePlaylist,
                            onOpenFavorites = libraryViewModel::openFavoritesShortcut,
                            onCloseFavorites = libraryViewModel::closeFavorites,
                            onCreatePlaylist = libraryViewModel::createPlaylist,
                            onRenamePlaylist = libraryViewModel::renamePlaylist,
                            onDeletePlaylist = libraryViewModel::deletePlaylist,
                            onAddToPlaylist = libraryViewModel::addToPlaylist,
                            onRemovePlaylistItem = libraryViewModel::removeFromPlaylist,
                            onMovePlaylistItem = libraryViewModel::movePlaylistItem,
                            onToggleFavorite = libraryViewModel::toggleFavorite,
                            onToggleSearch = libraryViewModel::toggleSearch,
                            onSearchQueryChange = libraryViewModel::setSearchQuery,
                            onSortOptionSelect = libraryViewModel::setSortOption,
                            onRefresh = libraryViewModel::refreshLibrary,
                            onOpenFilePicker = {
                                openFileLauncher.launch(
                                    arrayOf(
                                        "video/*",
                                        "audio/*",
                                        "application/x-matroska",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            onOpenPrivateVault = {
                                navController.navigate(PrivateVaultRoute) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) {
                                    launchSingleTop = true
                                }
                            },
                            onRequestPermission = ::requestRequiredPermissions,
                            onOpenAppSettings = ::openAppSettings,
                            onPlayItem = { items, idx -> libraryViewModel.requestPlay(items, idx) },
                            onPlayAudioOnly = { items, idx ->
                                libraryViewModel.requestPlay(items, idx, audioOnly = true)
                            },
                            onPlayItemsImmediate = libraryViewModel::playItemsImmediately,
                            onPlayOutputUri = libraryViewModel::playOutputUri,
                            onResolveResume = libraryViewModel::resolveResumeChoice,
                            onDismissResume = libraryViewModel::dismissResumePrompt,
                            onPlayNetworkStream = libraryViewModel::playNetworkStream,
                            onDeleteStreamHistory = libraryViewModel::deleteStreamHistory,
                            onClearStreamHistory = libraryViewModel::clearStreamHistory,
                            onRenameMedia = libraryViewModel::renameMedia,
                            onDeleteMedia = libraryViewModel::deleteMedia,
                            onMoveToVault = libraryViewModel::moveToPrivateVault,
                            onBuildShareIntent = libraryViewModel::buildShareIntent,
                            onBuildBatchShareIntent = libraryViewModel::buildBatchShareIntent,
                            onInspectMediaInfo = libraryViewModel::inspectMediaInfo,
                            onStartTrim = { item, s, e ->
                                libraryViewModel.videoTrimmer.startTrim(item.uri, item.title, s, e)
                            },
                            onCancelTrim = libraryViewModel.videoTrimmer::cancel,
                            onResetTrim = libraryViewModel.videoTrimmer::reset,
                            onStartMp3Convert = { item, kbps ->
                                libraryViewModel.audioConverter.startConvertToMp3(item.uri, item.title, kbps)
                            },
                            onCancelMp3Convert = libraryViewModel.audioConverter::cancel,
                            onResetMp3Convert = libraryViewModel.audioConverter::reset,
                            onSetVolumeBoost = { pct -> libraryViewModel.setVolumeBoostPercent(pct) },
                            onToggleEqualizer = { en ->
                                val svc = boundService ?: PlaybackService.activeService
                                if (svc != null) {
                                    svc.setEqualizerEnabled(en)
                                } else {
                                    libraryViewModel.setEqualizerConfig(
                                        en,
                                        prefs.eqPresetIndex,
                                        prefs.eqPreAmp,
                                        prefs.eqBands
                                    )
                                }
                            },
                            onSelectEqPreset = { idx ->
                                val svc = boundService ?: PlaybackService.activeService
                                if (svc != null) {
                                    svc.selectEqualizerPreset(idx)
                                } else {
                                    libraryViewModel.setEqualizerConfig(
                                        true,
                                        idx,
                                        prefs.eqPreAmp,
                                        prefs.eqBands
                                    )
                                }
                            },
                            onChangeEqPreAmp = { db ->
                                val svc = boundService ?: PlaybackService.activeService
                                if (svc != null) {
                                    svc.setEqualizerPreAmp(db)
                                } else {
                                    libraryViewModel.setEqualizerConfig(
                                        prefs.eqEnabled,
                                        prefs.eqPresetIndex,
                                        db,
                                        prefs.eqBands
                                    )
                                }
                            },
                            onChangeEqBand = { idx, db ->
                                val svc = boundService ?: PlaybackService.activeService
                                if (svc != null) {
                                    svc.setEqualizerBand(idx, db)
                                } else {
                                    val updated = prefs.eqBands.toMutableList()
                                    while (updated.size <= idx) updated.add(0f)
                                    updated[idx] = db
                                    libraryViewModel.setEqualizerConfig(
                                        prefs.eqEnabled,
                                        -1,
                                        prefs.eqPreAmp,
                                        updated
                                    )
                                }
                            },
                            onSetSleepTimer = { mode, mins ->
                                val svc = boundService ?: PlaybackService.activeService
                                if (svc != null) {
                                    svc.setSleepTimer(mode, mins)
                                } else {
                                    libraryViewModel.showStatusMessage("Start playback to use the sleep timer")
                                }
                            },
                            onClearStatusMessage = libraryViewModel::clearStatusMessage,
                            onOpenActivePlayer = {
                                navController.navigate(PlayerRoute) {
                                    launchSingleTop = true
                                }
                            },
                            onToggleMiniPlayPause = {
                                (boundService ?: PlaybackService.activeService)?.togglePlayPause()
                            },
                            onStopMiniPlayer = {
                                (boundService ?: PlaybackService.activeService)?.stopPlaybackAndService()
                            }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            uiState = libraryState,
                            viewModel = libraryViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<PrivateVaultRoute> {
                        PrivateVaultScreen(
                            hasPinSet = libraryState.privatePinHash != null,
                            isUnlocked = libraryState.isVaultUnlocked,
                            flagSecureEnabled = prefs.flagSecurePrivate,
                            privateFiles = libraryState.privateFiles,
                            onBack = {
                                libraryViewModel.lockVault()
                                navController.popBackStack()
                            },
                            onUnlockWithPin = libraryViewModel::unlockVaultWithPin,
                            onSetupPin = libraryViewModel::setupVaultPin,
                            onLockVault = libraryViewModel::lockVault,
                            onPlayPrivateItems = { items, idx ->
                                libraryViewModel.playItemsImmediately(items, idx)
                            },
                            onRestoreFile = libraryViewModel::restoreFromPrivateVault,
                            onRenameFile = libraryViewModel::renamePrivateEntry,
                            onDeleteFile = libraryViewModel::deletePrivateEntry,
                            onShareItem = libraryViewModel::buildShareIntent
                        )
                    }

                    composable<PlayerRoute> {
                        val activeSvc = boundService ?: PlaybackService.activeService
                        PlayerScreen(
                            playbackState = playbackState,
                            serviceInstance = activeSvc,
                            isInPictureInPicture = isInPipMode,
                            supportsPip = pipAllowed,
                            nightModeEnabled = libraryState.nightModeEnabled,
                            nightModeWarmth = libraryState.nightModeWarmth,
                            favoriteKeys = libraryState.favoriteKeys,
                            playlists = libraryState.playlists,
                            swipeGesturesEnabled = prefs.swipeGesturesEnabled,
                            swipeSensitivity = prefs.swipeSensitivity,
                            doubleTapSkipSeconds = prefs.doubleTapSkipSeconds,
                            keepScreenOnEnabled = prefs.keepScreenOn,
                            orientationMode = prefs.orientationMode,
                            popupPlayerEnabled = prefs.popupPlayerEnabled,
                            volumeBoostLimitPercent = prefs.volumeBoostLimitPercent,
                            flagSecurePrivateEnabled = prefs.flagSecurePrivate,
                            onSetNightMode = libraryViewModel::setNightMode,
                            onToggleFavorite = libraryViewModel::toggleFavorite,
                            onAddToPlaylist = { pid, pname, item ->
                                libraryViewModel.addToPlaylist(pid, pname, listOf(item))
                            },
                            onCreatePlaylistWithItem = { pname, item ->
                                libraryViewModel.createPlaylist(pname, listOf(item))
                            },
                            onNavigateBack = {
                                if (!prefs.backgroundPlayEnabled) {
                                    activeSvc?.pause()
                                }
                                navController.popBackStack()
                            },
                            onEnterBackgroundPlay = { navController.popBackStack() },
                            onEnterPip = { enterPipIfSupported() },
                            onEnterPopupPlayer = requestEnterPopupPlayer,
                            onPickExternalSubtitle = {
                                openSubtitleLauncher.launch(arrayOf("*/*"))
                            }
                        )
                    }
                }

                if (showOverlayRationaleDialog) {
                    AlertDialog(
                        onDismissRequest = { showOverlayRationaleDialog = false },
                        title = { Text(stringResource(R.string.overlay_permission_title)) },
                        text = { Text(stringResource(R.string.overlay_permission_rationale)) },
                        dismissButton = {
                            if (pipAllowed && playbackState.currentItem?.isAudio == false) {
                                OutlinedButton(
                                    onClick = {
                                        showOverlayRationaleDialog = false
                                        enterPipIfSupported()
                                    }
                                ) {
                                    Text("Use PiP")
                                }
                            } else {
                                TextButton(onClick = { showOverlayRationaleDialog = false }) {
                                    Text("Cancel")
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showOverlayRationaleDialog = false
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:$packageName")
                                    )
                                    overlayPermissionLauncher.launch(intent)
                                }
                            ) {
                                Text("Grant Permission")
                            }
                        }
                    )
                }

                if (showOverlayDeniedDialog) {
                    AlertDialog(
                        onDismissRequest = { showOverlayDeniedDialog = false },
                        title = { Text("Overlay Permission Denied") },
                        text = {
                            Text("Display over other apps permission was not granted, so the floating popup window cannot open. Picture-in-Picture mode remains available.")
                        },
                        dismissButton = {
                            TextButton(onClick = { showOverlayDeniedDialog = false }) {
                                Text("Close")
                            }
                        },
                        confirmButton = {
                            if (pipAllowed && playbackState.currentItem?.isAudio == false) {
                                Button(
                                    onClick = {
                                        showOverlayDeniedDialog = false
                                        enterPipIfSupported()
                                    }
                                ) {
                                    Text("Open Picture-in-Picture")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (PlaybackService.activeService != null || PlaybackService.uiState.value.hasActiveSession) {
            bindPlaybackService()
        }
    }

    private fun bindPlaybackService() {
        if (!isServiceBound) {
            val intent = Intent(this, PlaybackService::class.java)
            isServiceBound = bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    override fun onResume() {
        super.onResume()
        syncPermissionState()
    }

    override fun onStop() {
        super.onStop()
        if (isServiceBound) {
            runCatching { unbindService(serviceConnection) }
            isServiceBound = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            val state = PlaybackService.uiState.value
            val pipEnabled = libraryViewModel.uiState.value.preferences.pipEnabled
            if (pipEnabled &&
                isOnPlayerDestination &&
                state.isPlaying &&
                state.currentItem?.isAudio == false &&
                !state.audioOnlyMode &&
                !state.isPopupMode
            ) {
                enterPipIfSupported()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val state = PlaybackService.uiState.value
            val params = PiPHelper.buildParams(
                context = this,
                isPlaying = state.isPlaying,
                videoWidth = state.videoWidth,
                videoHeight = state.videoHeight
            )
            enterPictureInPictureMode(params)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            PlaybackService.ACTION_OPEN_PLAYER -> {
                pendingNavigateToPlayer = true
            }
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                libraryViewModel.openExternalUri(dataUri)
            }
        }
    }

    private fun requiredMediaPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasMediaReadPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val videoOk = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            val audioOk = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            videoOk || audioOk
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun syncPermissionState() {
        val granted = hasMediaReadPermission()
        val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val permanentlyDenied = !granted &&
            !ActivityCompat.shouldShowRequestPermissionRationale(this, mediaPerm) &&
            getPreferences(Context.MODE_PRIVATE).getBoolean("asked_media_perm", false)
        libraryViewModel.updatePermissionState(
            granted = granted,
            permanentlyDenied = permanentlyDenied
        )
    }

    private fun requestRequiredPermissions() {
        getPreferences(Context.MODE_PRIVATE).edit().putBoolean("asked_media_perm", true).apply()
        permissionLauncher.launch(requiredMediaPermissions())
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }
}
