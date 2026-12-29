package com.example

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Rational
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.MusicAiViewModel
import com.example.ai.configureAppCheck
import com.example.connections.ConnectionsViewModel
import com.example.connections.YtdlnisConnector
import com.example.data.AnimatedThemeStyle
import com.example.data.LyricsRepository
import com.example.updates.UpdateViewModel
import com.example.data.NavTab
import com.example.data.NowPlayingStyle
import com.example.data.PlaylistIoManager
import com.example.data.RefreshRateMode
import com.example.data.TrackLyrics
import com.example.playback.FloatingBubbleService
import com.example.playback.WaveformExtractor
import com.example.ui.MainViewModel
import com.example.ui.components.DisplaySettingsDialog
import com.example.ui.components.FloatingBubbleOverlay
import com.example.ui.components.FolderPickerSheet
import com.example.ui.components.ListOptionsBottomSheet
import com.example.ui.components.LocalScrollActivityTracker
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.ReactiveThemeBackground
import com.example.ui.components.ScrollActivityTracker
import com.example.ui.components.SonoraBackgroundLayer
import com.example.ui.components.SonoraBottomNavBar
import com.example.ui.components.SonoraContextMenuDialog
import com.example.ui.components.clearCustomBackgroundFiles
import com.example.ui.components.rememberAdaptiveScreenCornerRadiusDp
import com.example.ui.components.rememberAudioReactiveSnapshot
import com.example.ui.components.saveCustomBackgroundImage
import com.example.ui.screens.AddToPlaylistBottomSheet
import com.example.ui.screens.BubbleCustomizerBottomSheet
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.CreatePlaylistDialog
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LyricsBottomSheet
import com.example.ui.screens.MusicAiBottomSheet
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.NowPlayingWaveLayout
import com.example.ui.screens.PipPlayerContent
import com.example.ui.screens.QueuePlaylistsScreen
import com.example.ui.screens.RenamePlaylistDialog
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTimerBottomSheet
import com.example.ui.screens.ThemeStyleBottomSheet
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraBgForestTop
import com.example.ui.theme.SonoraBgObsidian
import com.example.ui.theme.SonoraTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val sonoraApp: SonoraApp
        get() = application as SonoraApp

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            repository = sonoraApp.repository,
            preferences = sonoraApp.preferences,
            playbackController = sonoraApp.playbackController,
        )
    }

    private val aiViewModel: MusicAiViewModel by viewModels {
        MusicAiViewModel.Factory(appContext = applicationContext)
    }

    private val connectionsViewModel: ConnectionsViewModel by viewModels {
        ConnectionsViewModel.Factory(appContext = applicationContext)
    }

    private val updateViewModel: UpdateViewModel by viewModels {
        UpdateViewModel.Factory(appContext = applicationContext)
    }

    private val inPipMode = mutableStateOf(false)
    private val hasOverlayPermissionState = mutableStateOf(false)
    @Volatile
    private var suppressAutoBubbleOnce = false

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> {
                    sonoraApp.playbackController.togglePlayPause()
                    updatePipParams()
                }
                ACTION_PIP_NEXT -> sonoraApp.playbackController.skipNext()
                ACTION_PIP_PREV -> sonoraApp.playbackController.skipPrevious()
            }
        }
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        hasOverlayPermissionState.value = FloatingBubbleService.canDrawOverlays(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        requestPreferredHighRefreshRate()
        hasOverlayPermissionState.value = FloatingBubbleService.canDrawOverlays(this)
        connectionsViewModel.handleIncomingIntent(intent)

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_NEXT)
            addAction(ACTION_PIP_PREV)
        }
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
            SonoraTheme(style = prefs.appThemeStyle) {
                val pipMetaFlow = remember(viewModel) {
                    viewModel.playbackState
                        .map { it.isPlaying to it.currentTrack?.id }
                        .distinctUntilChanged()
                }
                val pipMeta by pipMetaFlow.collectAsStateWithLifecycle(initialValue = false to null)
                val isPip by inPipMode
                val hasOverlay by hasOverlayPermissionState

                LaunchedEffect(pipMeta) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        updatePipParams()
                    }
                }

                LaunchedEffect(prefs.performanceConfig.refreshRateMode) {
                    requestPreferredHighRefreshRate(prefs.performanceConfig.refreshRateMode)
                }

                LaunchedEffect(prefs.performanceConfig.ramCacheProfile) {
                    sonoraApp.applyRamCacheProfile(prefs.performanceConfig.ramCacheProfile)
                }

                if (isPip) {
                    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
                    val posMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
                    PipPlayerContent(playback = playback.copy(positionMs = posMs))
                } else {
                    SonoraMainRoot(
                        viewModel = viewModel,
                        aiViewModel = aiViewModel,
                        connectionsViewModel = connectionsViewModel,
                        updateViewModel = updateViewModel,
                        hasOverlayPermission = hasOverlay,
                        onSuppressAutoBubble = { suppressAutoBubbleOnce = true },
                        onRequestOverlayPermission = { openOverlayPermissionSettings() },
                        onLaunchSystemBubbleNow = {
                            suppressAutoBubbleOnce = false
                            if (FloatingBubbleService.canDrawOverlays(this)) {
                                sonoraApp.playbackController.setInAppBubbleVisible(false)
                                FloatingBubbleService.appInForeground = false
                                FloatingBubbleService.show(this, force = true)
                                moveTaskToBack(true)
                            } else {
                                openOverlayPermissionSettings()
                            }
                        },
                        onPinLauncherShortcut = { title -> requestPinShortcut(title) },
                    )
                }
            }
        }
    }

    private fun requestPreferredHighRefreshRate(mode: RefreshRateMode = RefreshRateMode.AUTO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching {
            val displayManager = getSystemService(DisplayManager::class.java) ?: return
            val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return
            val currentMode = display.mode ?: return
            val sameResModes = display.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            val targetMode = when (mode) {
                RefreshRateMode.HZ_60 -> sameResModes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                RefreshRateMode.AUTO, RefreshRateMode.HZ_120 -> sameResModes.maxByOrNull { it.refreshRate }
            }
            if (targetMode != null && targetMode.modeId != window.attributes.preferredDisplayModeId) {
                val params = window.attributes
                params.preferredDisplayModeId = targetMode.modeId
                window.attributes = params
            }
        }
    }

    override fun onStart() {
        super.onStart()
        FloatingBubbleService.appInForeground = true
        suppressAutoBubbleOnce = false
        sonoraApp.playbackController.setAppInForeground(true)
        sonoraApp.playbackController.setInAppBubbleVisible(false)
        hasOverlayPermissionState.value = FloatingBubbleService.canDrawOverlays(this)
        // Always hide external bubble once user is back inside the app
        FloatingBubbleService.hide(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        connectionsViewModel.handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        FloatingBubbleService.appInForeground = true
        FloatingBubbleService.hide(this)
        connectionsViewModel.refreshEnvironment()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            FloatingBubbleService.appInForeground = true
            FloatingBubbleService.hide(this)
        }
    }

    override fun onStop() {
        super.onStop()
        FloatingBubbleService.appInForeground = false
        sonoraApp.playbackController.setAppInForeground(false)
        val shouldSuppress = suppressAutoBubbleOnce
        val autoBubble = viewModel.userPreferences.value.autoFloatingBubbleOnExit
        val isPlaying = viewModel.playbackState.value.isPlaying
        val hasTrack = viewModel.playbackState.value.currentTrack != null
        val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInPictureInPictureMode else false

        if (!shouldSuppress && autoBubble && hasTrack && isPlaying && !isPip && !isChangingConfigurations &&
            FloatingBubbleService.canDrawOverlays(this)
        ) {
            FloatingBubbleService.show(this)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (suppressAutoBubbleOnce) return
        val autoBubble = viewModel.userPreferences.value.autoFloatingBubbleOnExit
        val hasTrack = viewModel.playbackState.value.currentTrack != null
        val isPlaying = viewModel.playbackState.value.isPlaying

        if (autoBubble && hasTrack && isPlaying) {
            if (FloatingBubbleService.canDrawOverlays(this)) {
                FloatingBubbleService.appInForeground = false
                FloatingBubbleService.show(this)
            } else if (viewModel.userPreferences.value.bubbleConfig.usePipFallback &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ) {
                runCatching { enterPictureInPictureMode(buildPipParams()) }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode.value = isInPictureInPictureMode
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(): PictureInPictureParams {
        val isPlaying = viewModel.playbackState.value.isPlaying
        val prevAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_previous),
                getString(R.string.pip_action_prev),
                getString(R.string.pip_action_prev),
                PendingIntent.getBroadcast(
                    this,
                    1,
                    Intent(ACTION_PIP_PREV).setPackage(packageName),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        } else null
        val playPauseAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            RemoteAction(
                Icon.createWithResource(
                    this,
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                ),
                getString(if (isPlaying) R.string.pip_action_pause else R.string.pip_action_play),
                getString(if (isPlaying) R.string.pip_action_pause else R.string.pip_action_play),
                PendingIntent.getBroadcast(
                    this,
                    2,
                    Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        } else null
        val nextAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_next),
                getString(R.string.pip_action_next),
                getString(R.string.pip_action_next),
                PendingIntent.getBroadcast(
                    this,
                    3,
                    Intent(ACTION_PIP_NEXT).setPackage(packageName),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        } else null

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (prevAction != null && playPauseAction != null && nextAction != null) {
            builder.setActions(listOf(prevAction, playPauseAction, nextAction))
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { setPictureInPictureParams(buildPipParams()) }
        }
    }

    private fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            suppressAutoBubbleOnce = true
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            )
            runCatching { overlaySettingsLauncher.launch(intent) }
        }
    }

    private fun requestPinShortcut(title: String): Boolean {
        return if (ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            val shortcut = ShortcutInfoCompat.Builder(this, "sonora_${title.hashCode()}")
                .setShortLabel(title.take(18))
                .setLongLabel(title)
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(
                    Intent(this, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                    },
                )
                .build()
            ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
            true
        } else {
            false
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PIP_PLAY_PAUSE = "com.example.ACTION_PIP_PLAY_PAUSE"
        const val ACTION_PIP_NEXT = "com.example.ACTION_PIP_NEXT"
        const val ACTION_PIP_PREV = "com.example.ACTION_PIP_PREV"
    }
}

@Composable
private fun SonoraMainRoot(
    viewModel: MainViewModel,
    aiViewModel: MusicAiViewModel,
    connectionsViewModel: ConnectionsViewModel,
    updateViewModel: UpdateViewModel,
    hasOverlayPermission: Boolean,
    onSuppressAutoBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onLaunchSystemBubbleNow: () -> Unit,
    onPinLauncherShortcut: (String) -> Boolean,
) {
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val header by viewModel.libraryHeader.collectAsStateWithLifecycle()
    val visibleTracks by viewModel.visibleLibraryTracks.collectAsStateWithLifecycle()
    val allRawTracks by viewModel.allRawTracks.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val stats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val equalizer by viewModel.equalizerState.collectAsStateWithLifecycle()
    val dialogs by viewModel.dialogs.collectAsStateWithLifecycle()
    val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
    val hasCompletedInitialLoad by viewModel.hasCompletedInitialLoad.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val isSelectionMode by viewModel.isSelectionMode.collectAsStateWithLifecycle()
    val selectedTrackIds by viewModel.selectedTrackIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFormat by viewModel.searchFormatFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsStateWithLifecycle()
    val aiAssistantState by aiViewModel.assistantState.collectAsStateWithLifecycle()
    val aiPlaylistState by aiViewModel.playlistState.collectAsStateWithLifecycle()
    val connectionsState by connectionsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    var showAiSheet by remember { mutableStateOf(false) }
    var showConnectionsScreen by remember { mutableStateOf(false) }
    var showBubbleCustomizer by remember { mutableStateOf(false) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    var externalImportedLyrics by remember { mutableStateOf<TrackLyrics?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    var requestedInitialPerm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        connectionsViewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        updateViewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        connectionsViewModel.openConnectionsRequested.collectLatest {
            viewModel.playbackController.setNowPlayingOpen(false)
            viewModel.playbackController.setInAppBubbleVisible(false)
            viewModel.selectTab(NavTab.SETTINGS)
            showConnectionsScreen = true
        }
    }

    LaunchedEffect(connectionsState.pendingSharedLink?.id) {
        if (connectionsState.pendingSharedLink != null) {
            viewModel.playbackController.setNowPlayingOpen(false)
            viewModel.selectTab(NavTab.SETTINGS)
            showConnectionsScreen = true
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        viewModel.onPermissionResult(result[audioPerm] == true)
    }

    val launchAudioPermission: () -> Unit = {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
        audioPermissionLauncher.launch(perms)
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && !requestedInitialPerm) {
            requestedInitialPerm = true
            launchAudioPermission()
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        uri?.let { viewModel.addSafFolder(it) }
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        viewModel.importAudioFiles(uris)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            val ok = PlaylistIoManager.writeTextToUri(context, uri, content)
            viewModel.showMessage(
                if (ok) "Lista exportada correctamente (.json)" else "No se pudo guardar el archivo",
            )
        }
    }

    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri: Uri? ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            val ok = PlaylistIoManager.writeTextToUri(context, uri, content)
            viewModel.showMessage(
                if (ok) "Lista exportada correctamente (.m3u8)" else "No se pudo guardar el archivo",
            )
        }
    }

    val importPlaylistLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val fallbackName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.ifBlank { "Lista importada" }
            ?: "Lista importada"
        val parsed = PlaylistIoManager.readAndParsePlaylists(
            context = context,
            uri = uri,
            fallbackName = fallbackName,
            allTracks = allRawTracks,
        )
        viewModel.importPlaylists(parsed)
    }

    val backgroundPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val savedPath = saveCustomBackgroundImage(context, uri)
        if (savedPath != null) {
            viewModel.setCustomBackgroundImage(savedPath)
        } else {
            viewModel.showMessage("No se pudo cargar la imagen seleccionada")
        }
    }

    val importLrcLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val track = playback.currentTrack ?: return@rememberLauncherForActivityResult
        uiScope.launch {
            val imported = LyricsRepository.importLocalLrc(context, uri, track)
            if (imported != null) {
                externalImportedLyrics = imported
                viewModel.showMessage(
                    if (imported.isSynced) "Letra sincronizada importada (.lrc)"
                    else "Letra de texto importada",
                )
            } else {
                viewModel.showMessage("No se pudo leer el archivo de letra")
            }
        }
    }

    val launchBackgroundPicker: () -> Unit = {
        onSuppressAutoBubble()
        backgroundPhotoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    BackHandler(enabled = true) {
        if (selectedTab == NavTab.SETTINGS && showConnectionsScreen) {
            showConnectionsScreen = false
            return@BackHandler
        }
        val handled = viewModel.handleBackPressed()
        if (!handled && context is ComponentActivity) {
            context.moveTaskToBack(true)
        }
    }

    val availableFormats = remember(allRawTracks) {
        allRawTracks.map { it.format.uppercase() }.distinct().sorted()
    }

    // Customizable background (theme gradient, preset wallpaper, or user gallery photo) + subtle rhythm layer
    val isLowPowerMode = prefs.performanceConfig.gameModeEnabled || prefs.performanceConfig.performanceModeEnabled
    val scrollTracker = remember { ScrollActivityTracker() }
    val screenCornerDp = rememberAdaptiveScreenCornerRadiusDp(prefs.performanceConfig.screenEdgeShape)
    val mainEffectiveTheme = if (isLowPowerMode) AnimatedThemeStyle.NONE else prefs.animatedThemeStyle
    val mainReactiveState = rememberAudioReactiveSnapshot(
        style = mainEffectiveTheme,
        isPlaying = playback.isPlaying && !isLowPowerMode,
        lowPowerMode = isLowPowerMode,
    )

    // Pre-extract waveforms for adjacent queue tracks in the background so switching tracks feels instant
    LaunchedEffect(playback.currentTrack?.id, playback.currentIndex, isLowPowerMode) {
        if (isLowPowerMode || playback.queue.isEmpty() || playback.currentIndex !in playback.queue.indices) {
            return@LaunchedEffect
        }
        val neighbors = listOfNotNull(
            playback.queue.getOrNull(playback.currentIndex + 1),
            playback.queue.getOrNull(playback.currentIndex - 1),
        )
        neighbors.forEach { neighbor ->
            val dur = neighbor.durationMs.coerceAtLeast(1L)
            if (WaveformExtractor.peekMemoryCache(neighbor.id, neighbor.contentUri, dur, neighbor.fileSizeBytes) == null) {
                runCatching {
                    WaveformExtractor.extractWaveform(
                        context = context,
                        trackId = neighbor.id,
                        contentUri = neighbor.contentUri,
                        durationMs = dur,
                        fileSizeBytes = neighbor.fileSizeBytes,
                        formatHint = neighbor.format,
                        mimeTypeHint = neighbor.mimeType,
                    )
                }
            }
        }
    }

    CompositionLocalProvider(LocalScrollActivityTracker provides scrollTracker) {
    Box(modifier = Modifier.fillMaxSize()) {
        SonoraBackgroundLayer(
            config = prefs.backgroundConfig,
            lowPowerMode = isLowPowerMode,
            disableBlur = isLowPowerMode,
        )
        ReactiveThemeBackground(
            style = mainEffectiveTheme,
            snapshotProvider = { mainReactiveState.value },
            screenEdgeCornerRadius = screenCornerDp,
            modifier = Modifier.alpha(0.48f),
        )

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val goingForward = targetState.ordinal > initialState.ordinal
                        val enterSpec = slideInHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> if (goingForward) fullWidth / 5 else -fullWidth / 5 },
                        ) + fadeIn(tween(180, easing = FastOutSlowInEasing))
                        val exitSpec = slideOutHorizontally(
                            animationSpec = tween(190, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> if (goingForward) -fullWidth / 6 else fullWidth / 6 },
                        ) + fadeOut(tween(150, easing = FastOutSlowInEasing))
                        enterSpec togetherWith exitSpec
                    },
                    label = "main_tab_transition",
                ) { tab ->
                    when (tab) {
                        NavTab.LIBRARY -> {
                            LibraryScreen(
                                header = header,
                                tracks = visibleTracks,
                                allRawTracks = allRawTracks,
                                folders = folders,
                                displayOptions = prefs.displayOptions,
                                playback = playback,
                                hasPermission = hasPermission,
                                isInitialLoading = !hasCompletedInitialLoad || (isScanning && allRawTracks.isEmpty()),
                                isSelectionMode = isSelectionMode,
                                selectedTrackIds = selectedTrackIds,
                                onBackToCategories = { viewModel.navigateLibraryCategories() },
                                onOpenMode = { mode, title -> viewModel.openLibraryMode(mode, title) },
                                onOpenAllSongs = { viewModel.openAllSongs() },
                                onOpenFolder = { viewModel.openFolderFilter(it) },
                                onOpenAlbum = { viewModel.openAlbumFilter(it) },
                                onOpenArtist = { viewModel.openArtistFilter(it) },
                                onOpenFormat = { viewModel.openFormatFilter(it) },
                                onOpenRated = { viewModel.openRatedSongs() },
                                onOpenMostPlayed = { viewModel.openMostPlayedSongs() },
                                onRemoveFromActivePlaylist = { plId, trackId ->
                                    viewModel.removeTrackFromPlaylist(plId, trackId)
                                },
                                onTrackClick = { track ->
                                    if (isSelectionMode) {
                                        viewModel.toggleTrackSelected(track.id)
                                    } else {
                                        viewModel.playTrackFromList(visibleTracks, track)
                                    }
                                },
                                onShufflePlay = { viewModel.playShuffled(visibleTracks) },
                                onPlayAll = {
                                    if (visibleTracks.isNotEmpty()) {
                                        viewModel.playTrackFromList(visibleTracks, visibleTracks.first())
                                    }
                                },
                                onOpenSearch = { viewModel.selectTab(NavTab.SEARCH) },
                                onToggleSelectionMode = { viewModel.toggleSelectionMode(it) },
                                onSelectAll = { viewModel.selectAllVisible() },
                                onEnqueueSelected = { viewModel.enqueueSelectedTracks() },
                                onAddSelectedToPlaylist = {
                                    val ids = selectedTrackIds.toList()
                                    if (ids.isNotEmpty()) {
                                        viewModel.updateDialogs { it.copy(showAddToPlaylistSheet = ids) }
                                    }
                                },
                                onOpenContextMenu = { viewModel.updateDialogs { it.copy(showContextMenu = true) } },
                                onOpenAiAssistant = { showAiSheet = true },
                                onOpenThemes = { viewModel.updateDialogs { it.copy(showThemePickerSheet = true) } },
                                onRequestPermission = {
                                    onSuppressAutoBubble()
                                    launchAudioPermission()
                                },
                                onOpenFolderPicker = { viewModel.updateDialogs { it.copy(showFolderPicker = true) } },
                                onCreateDemoTracks = { viewModel.createDemoTracks() },
                                onOpenSettings = { viewModel.selectTab(NavTab.SETTINGS) },
                                onChangeListLayoutMode = { viewModel.setListLayoutMode(it) },
                                preloadCount = prefs.performanceConfig.listPreloadCount,
                            )
                        }

                        NavTab.EQUALIZER -> {
                            EqualizerScreen(
                                equalizer = equalizer,
                                onToggleEq = { viewModel.playbackController.setEqualizerEnabled(it) },
                                onSetBand = { idx, level -> viewModel.playbackController.setEqualizerBandLevel(idx, level) },
                                onSetPreampDb = { viewModel.playbackController.setEqualizerPreampDb(it) },
                                onSetToneEnabled = { viewModel.playbackController.setEqualizerToneEnabled(it) },
                                onSetBassBoost = { viewModel.playbackController.setEqualizerBassBoost(it) },
                                onSetTrebleBoost = { viewModel.playbackController.setEqualizerTrebleBoost(it) },
                                onSetLimiterEnabled = { viewModel.playbackController.setEqualizerLimiterEnabled(it) },
                                onSetVirtualizer = { viewModel.playbackController.setEqualizerVirtualizer(it) },
                                onSetReverbEnabled = { viewModel.playbackController.setEqualizerReverbEnabled(it) },
                                onSetReverbPreset = { viewModel.playbackController.setEqualizerReverbPreset(it) },
                                onSetReverbMix = { viewModel.playbackController.setEqualizerReverbMix(it) },
                                onSetBalance = { viewModel.playbackController.setEqualizerBalance(it) },
                                onSetMono = { viewModel.playbackController.setEqualizerMono(it) },
                                onSelectPreset = { viewModel.playbackController.applyEqualizerPreset(it) },
                                onSelectCustomPreset = { viewModel.playbackController.applyCustomEqualizerPreset(it) },
                                onSaveCustomPreset = { name ->
                                    viewModel.playbackController.saveCurrentAsCustomPreset(name)
                                    viewModel.showMessage("Preajuste \"$name\" guardado")
                                },
                                onDeleteCustomPreset = { idx ->
                                    viewModel.playbackController.deleteCustomPreset(idx)
                                    viewModel.showMessage("Preajuste eliminado")
                                },
                                onResetEq = { viewModel.playbackController.resetEqualizer() },
                                isPlaying = playback.isPlaying && !isLowPowerMode,
                                rhythmEnabled = !isLowPowerMode,
                            )
                        }
                        // Former ControlStudioScreen items moved into NavTab.SETTINGS below

                        NavTab.SEARCH -> {
                            SearchScreen(
                                query = searchQuery,
                                formatFilter = searchFormat,
                                availableFormats = availableFormats,
                                results = searchResults,
                                displayOptions = prefs.displayOptions,
                                playback = playback,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onSelectFormat = { viewModel.setSearchFormatFilter(it) },
                                onTrackClick = { track ->
                                    viewModel.playTrackFromList(searchResults, track)
                                },
                                onChangeListLayoutMode = { viewModel.setListLayoutMode(it) },
                                preloadCount = prefs.performanceConfig.listPreloadCount,
                            )
                        }

                        NavTab.QUEUE -> {
                            QueuePlaylistsScreen(
                                playback = playback,
                                playlists = playlists,
                                mostPlayedCount = mostPlayedTracks.size,
                                displayOptions = prefs.displayOptions,
                                onPlayQueueIndex = { viewModel.playbackController.playTrackAtQueueIndex(it) },
                                onRemoveFromQueue = { viewModel.playbackController.removeTrackFromQueue(it) },
                                onClearQueue = { viewModel.playbackController.clearQueue() },
                                onOpenMostPlayed = { viewModel.openMostPlayedSongs() },
                                onCreatePlaylist = { viewModel.updateDialogs { it.copy(showCreatePlaylistDialog = true) } },
                                onImportPlaylists = {
                                    onSuppressAutoBubble()
                                    importPlaylistLauncher.launch(
                                        arrayOf("application/json", "audio/x-mpegurl", "audio/mpegurl", "text/plain", "*/*"),
                                    )
                                },
                                onExportAllPlaylists = {
                                    onSuppressAutoBubble()
                                    pendingExportText = PlaylistIoManager.buildAllPlaylistsJson(playlists, allRawTracks)
                                    exportJsonLauncher.launch("music3000_listas.json")
                                },
                                onOpenPlaylist = { viewModel.openPlaylist(it) },
                                onRenamePlaylist = { pl ->
                                    viewModel.updateDialogs { it.copy(showRenamePlaylist = pl) }
                                },
                                onExportPlaylistJson = { pl ->
                                    onSuppressAutoBubble()
                                    pendingExportText = PlaylistIoManager.buildPlaylistJson(pl, allRawTracks)
                                    exportJsonLauncher.launch("${PlaylistIoManager.sanitizeFileName(pl.name)}.json")
                                },
                                onExportPlaylistM3u = { pl ->
                                    onSuppressAutoBubble()
                                    pendingExportText = PlaylistIoManager.buildPlaylistM3u(pl, allRawTracks)
                                    exportM3uLauncher.launch("${PlaylistIoManager.sanitizeFileName(pl.name)}.m3u8")
                                },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                preloadCount = prefs.performanceConfig.listPreloadCount,
                            )
                        }

                        NavTab.SETTINGS -> {
                            AnimatedContent(
                                targetState = showConnectionsScreen,
                                transitionSpec = {
                                    val enter = slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        initialOffsetX = { full -> if (targetState) full / 4 else -full / 4 },
                                    ) + fadeIn(tween(180, easing = FastOutSlowInEasing))
                                    val exit = slideOutHorizontally(
                                        animationSpec = tween(190, easing = FastOutSlowInEasing),
                                        targetOffsetX = { full -> if (targetState) -full / 6 else full / 6 },
                                    ) + fadeOut(tween(150, easing = FastOutSlowInEasing))
                                    enter togetherWith exit
                                },
                                label = "settings_connections_transition",
                            ) { inConnections ->
                                if (inConnections) {
                                    ConnectionsScreen(
                                        state = connectionsState,
                                        localTracks = allRawTracks,
                                        onBack = { showConnectionsScreen = false },
                                        onRefreshEnvironment = {
                                            connectionsViewModel.refreshEnvironment()
                                            connectionsViewModel.loadInitialPlaylistsIfConnected()
                                        },
                                        onSubmitManualUrl = { connectionsViewModel.submitManualLink(it) },
                                        onDismissPendingLink = { connectionsViewModel.dismissPendingLink() },
                                        onRemoveHistoryEntry = { connectionsViewModel.removeHistoryEntry(it) },
                                        onClearHistory = { connectionsViewModel.clearHistory() },
                                        onSaveClientId = { provider, id -> connectionsViewModel.saveClientId(provider, id) },
                                        onCopyRedirectUri = { uri ->
                                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                                            clipboard?.setPrimaryClip(ClipData.newPlainText("Music 3000 Redirect URI", uri))
                                            viewModel.showMessage("Redirect URI copiada al portapapeles")
                                        },
                                        onConnectProvider = { provider ->
                                            val authIntent = connectionsViewModel.buildAuthorizationIntent(provider)
                                            if (authIntent != null) {
                                                onSuppressAutoBubble()
                                                runCatching { context.startActivity(authIntent) }
                                                    .onFailure {
                                                        viewModel.showMessage("No se encontró un navegador para autorizar.")
                                                    }
                                            }
                                        },
                                        onDisconnectProvider = { connectionsViewModel.disconnect(it) },
                                        onRefreshPlaylists = { connectionsViewModel.refreshPlaylists(it) },
                                        onSelectPlaylist = { provider, pl -> connectionsViewModel.selectPlaylist(provider, pl) },
                                        onBackToPlaylists = { connectionsViewModel.clearSelectedPlaylist(it) },
                                        onSelectYtdlnisType = { connectionsViewModel.setYtdlnisDefaultType(it) },
                                        onToggleYtdlnisBackground = { connectionsViewModel.setYtdlnisBackground(it) },
                                        onSendToYtdlnis = { url, title, type ->
                                            onSuppressAutoBubble()
                                            connectionsViewModel.sendLinkToYtdlnis(context, url, title, type)
                                        },
                                        onOpenExternal = { url, provider ->
                                            onSuppressAutoBubble()
                                            val res = YtdlnisConnector.openExternalUrl(context, url, provider)
                                            if (res is com.example.connections.ExternalLaunchResult.Failed) {
                                                viewModel.showMessage(res.message)
                                            }
                                        },
                                        onOpenYtdlnisGitHub = {
                                            onSuppressAutoBubble()
                                            val res = YtdlnisConnector.openYtdlnisGitHub(context)
                                            if (res is com.example.connections.ExternalLaunchResult.Failed) {
                                                viewModel.showMessage(res.message)
                                            }
                                        },
                                        onRescanLibrary = { viewModel.rescanLibrary() },
                                        onPlayLocalTrack = { track ->
                                            showConnectionsScreen = false
                                            viewModel.playTrackFromList(allRawTracks, track)
                                        },
                                    )
                                } else {
                                    SettingsScreen(
                                        stats = stats,
                                        allTracks = allRawTracks,
                                        playback = playback,
                                        autoFloatingBubble = prefs.autoFloatingBubbleOnExit,
                                        bubbleConfig = prefs.bubbleConfig,
                                        currentThemeStyle = prefs.appThemeStyle,
                                        currentAnimatedTheme = prefs.animatedThemeStyle,
                                        performanceConfig = prefs.performanceConfig,
                                        hasOverlayPermission = hasOverlayPermission,
                                        onSelectThemeStyle = { viewModel.setAppThemeStyle(it) },
                                        onOpenThemesSheet = { viewModel.updateDialogs { it.copy(showThemePickerSheet = true) } },
                                        onOpenMostPlayed = { viewModel.openMostPlayedSongs() },
                                        onToggleGameMode = { viewModel.setGameModeEnabled(it) },
                                        onTogglePerformanceMode = { viewModel.setPerformanceModeEnabled(it) },
                                        onToggleAutoOptimizeOnExit = { viewModel.setAutoOptimizeOnExit(it) },
                                        onSelectRefreshRateMode = { viewModel.setRefreshRateMode(it) },
                                        onSelectRamCacheProfile = { viewModel.setRamCacheProfile(it) },
                                        onSetListPreloadCount = { viewModel.setListPreloadCount(it) },
                                        onSelectScreenEdgeShape = { viewModel.setScreenEdgeShape(it) },
                                        onOpenAppBatterySettings = {
                                            onSuppressAutoBubble()
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                            runCatching { context.startActivity(intent) }
                                        },
                                        onToggleAutoBubble = { viewModel.setAutoFloatingBubble(it) },
                                        onCustomizeBubble = { showBubbleCustomizer = true },
                                        onRequestOverlayPermission = onRequestOverlayPermission,
                                        onLaunchSystemBubbleNow = onLaunchSystemBubbleNow,
                                        onMinimizeInAppBubble = {
                                            viewModel.playbackController.setInAppBubbleVisible(true)
                                        },
                                        onStartSleepTimer = { viewModel.playbackController.startSleepTimerMinutes(it) },
                                        onSleepEndOfTrack = { viewModel.playbackController.setSleepTimerEndOfTrack() },
                                        onCancelSleepTimer = { viewModel.playbackController.cancelSleepTimer() },
                                        onToggleSleepFadeOut = { viewModel.playbackController.setSleepFadeOut(it) },
                                        onResetStats = { viewModel.resetListeningStats() },
                                        onOpenAiAssistant = { showAiSheet = true },
                                        onOpenConnections = {
                                            connectionsViewModel.refreshEnvironment()
                                            showConnectionsScreen = true
                                        },
                                        spotifyConnected = connectionsState.spotify.status == com.example.connections.OAuthStatus.CONNECTED,
                                        youtubeConnected = connectionsState.youtube.status == com.example.connections.OAuthStatus.CONNECTED,
                                        ytdlnisInstalled = connectionsState.ytdlnisInstalled,
                                        pendingSharedCount = if (connectionsState.pendingSharedLink != null) 1 else 0,
                                        updateState = updateState,
                                        onSaveUpdateRepo = { updateViewModel.saveGithubRepo(it) },
                                        onCheckForUpdates = { updateViewModel.checkForUpdates(force = true) },
                                        onToggleAutoUpdateCheck = { updateViewModel.setAutoCheckEnabled(it) },
                                        onOpenUpdateRelease = { url ->
                                            onSuppressAutoBubble()
                                            updateViewModel.openReleasePage(context, url)
                                        },
                                        onCheckUpdatesIfDue = {
                                            updateViewModel.checkIfDue(lowPowerMode = isLowPowerMode)
                                        },
                                        onRefreshUpdateHistory = {
                                            updateViewModel.refreshHistory(force = false)
                                        },
                                        onOpenFolders = { viewModel.updateDialogs { it.copy(showFolderPicker = true) } },
                                        onRescanLibrary = { viewModel.rescanLibrary() },
                                        onOpenLyrics = {
                                            if (playback.currentTrack != null) {
                                                viewModel.updateDialogs { it.copy(showLyricsSheet = true) }
                                            } else {
                                                viewModel.showMessage("Reproduce una canción primero para ver su letra")
                                            }
                                        },
                                        onOpenDisplaySettings = { viewModel.updateDialogs { it.copy(showDisplaySettings = true) } },
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom docked mini-player + 5-tab navigation bar
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    if (playback.currentTrack != null && !playback.isInAppBubbleVisible) {
                        MiniPlayerBar(
                            playback = playback,
                            positionMsFlow = viewModel.playbackPositionMs,
                            onExpand = { viewModel.playbackController.setNowPlayingOpen(true) },
                            onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                            onSkipNext = { viewModel.playbackController.skipNext() },
                            onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                    SonoraBottomNavBar(
                        selectedTab = selectedTab,
                        onSelectTab = { tab ->
                            showConnectionsScreen = false
                            viewModel.playbackController.setInAppBubbleVisible(false)
                            viewModel.selectTab(tab)
                        },
                    )
                }

                // In-app draggable circular floating bubble
                FloatingBubbleOverlay(
                    playback = playback,
                    config = prefs.bubbleConfig,
                    positionMsFlow = viewModel.playbackPositionMs,
                    rhythmReactive = !isLowPowerMode,
                    disableShadows = isLowPowerMode,
                    onExpand = { viewModel.playbackController.setNowPlayingOpen(true) },
                    onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                    onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                    onSkipNext = { viewModel.playbackController.skipNext() },
                    onDismiss = { viewModel.playbackController.setInAppBubbleVisible(false) },
                )
            }
        }

        // Full-screen Now Playing view (switches between Classic and Wave layout)
        AnimatedVisibility(
            visible = playback.isNowPlayingOpen && playback.currentTrack != null,
            enter = slideInVertically(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 2 },
            ) + fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(
                animationSpec = tween(210, easing = FastOutSlowInEasing),
                targetOffsetY = { it / 2 },
            ) + fadeOut(tween(160, easing = FastOutSlowInEasing)),
        ) {
            if (prefs.nowPlayingStyle == NowPlayingStyle.COMPACT_WAVE) {
                NowPlayingWaveLayout(
                    playback = playback,
                    positionMsFlow = viewModel.playbackPositionMs,
                    backgroundConfig = prefs.backgroundConfig,
                    animatedThemeStyle = prefs.animatedThemeStyle,
                    selectedTab = selectedTab,
                    lowPowerMode = isLowPowerMode,
                    screenEdgeCornerRadius = screenCornerDp,
                    onSelectTab = { tab ->
                        viewModel.playbackController.setInAppBubbleVisible(false)
                        viewModel.selectTab(tab)
                    },
                    onClose = { viewModel.playbackController.setNowPlayingOpen(false) },
                    onToggleStyle = { viewModel.toggleNowPlayingStyle() },
                    onMinimizeBubble = {
                        if (hasOverlayPermission) {
                            onLaunchSystemBubbleNow()
                        } else {
                            viewModel.playbackController.setInAppBubbleVisible(true)
                        }
                    },
                    onOpenSleepTimer = { viewModel.updateDialogs { it.copy(showSleepTimerSheet = true) } },
                    onOpenEqualizer = {
                        viewModel.playbackController.setNowPlayingOpen(false)
                        viewModel.selectTab(NavTab.EQUALIZER)
                    },
                    onOpenThemes = { viewModel.updateDialogs { it.copy(showThemePickerSheet = true) } },
                    onOpenSettings = { viewModel.updateDialogs { it.copy(showSettingsSheet = true) } },
                    onOpenLyrics = { viewModel.updateDialogs { it.copy(showLyricsSheet = true) } },
                    onOpenAiTrackInsight = {
                        playback.currentTrack?.let { aiViewModel.analyzeCurrentTrack(it) }
                        showAiSheet = true
                    },
                    onAddCurrentTrackToPlaylist = {
                        playback.currentTrack?.let { track ->
                            viewModel.updateDialogs { it.copy(showAddToPlaylistSheet = listOf(track.id)) }
                        }
                    },
                    onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                    onNext = { viewModel.playbackController.skipNext() },
                    onPrevious = { viewModel.playbackController.skipPrevious() },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                    onSetRating = { id, r -> viewModel.setTrackRating(id, r) },
                )
            } else {
                NowPlayingScreen(
                    playback = playback,
                    positionMsFlow = viewModel.playbackPositionMs,
                    stats = stats,
                    backgroundConfig = prefs.backgroundConfig,
                    animatedThemeStyle = prefs.animatedThemeStyle,
                    lowPowerMode = isLowPowerMode,
                    screenEdgeCornerRadius = screenCornerDp,
                    onClose = { viewModel.playbackController.setNowPlayingOpen(false) },
                    onToggleStyle = { viewModel.toggleNowPlayingStyle() },
                    onOpenSettings = { viewModel.updateDialogs { it.copy(showSettingsSheet = true) } },
                    onOpenLyrics = { viewModel.updateDialogs { it.copy(showLyricsSheet = true) } },
                    onMinimizeBubble = {
                        if (hasOverlayPermission) {
                            onLaunchSystemBubbleNow()
                        } else {
                            viewModel.playbackController.setInAppBubbleVisible(true)
                        }
                    },
                    onOpenSleepTimer = { viewModel.updateDialogs { it.copy(showSleepTimerSheet = true) } },
                    onOpenStats = {
                        viewModel.playbackController.setNowPlayingOpen(false)
                        viewModel.selectTab(NavTab.SETTINGS)
                    },
                    onOpenAiTrackInsight = {
                        playback.currentTrack?.let { aiViewModel.analyzeCurrentTrack(it) }
                        showAiSheet = true
                    },
                    onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                    onNext = { viewModel.playbackController.skipNext() },
                    onPrevious = { viewModel.playbackController.skipPrevious() },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                    onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                    onSetRating = { id, r -> viewModel.setTrackRating(id, r) },
                )
            }
        }

        // Dialogs & Bottom Sheets
        if (dialogs.showContextMenu) {
            SonoraContextMenuDialog(
                title = header.title,
                onDismiss = { viewModel.updateDialogs { it.copy(showContextMenu = false) } },
                onSelectFolders = { viewModel.updateDialogs { it.copy(showFolderPicker = true) } },
                onRescan = { viewModel.rescanLibrary() },
                onAddShortcut = {
                    val ok = onPinLauncherShortcut(header.title)
                    if (!ok) viewModel.updateDialogs { it.copy(showContextMenu = false) }
                },
                onListOptions = { viewModel.updateDialogs { it.copy(showListOptionsSheet = true) } },
                onSleepTimer = { viewModel.updateDialogs { it.copy(showSleepTimerSheet = true) } },
                onListeningStats = { viewModel.selectTab(NavTab.SETTINGS) },
                onOpenThemes = { viewModel.updateDialogs { it.copy(showThemePickerSheet = true) } },
            )
        }

        if (dialogs.showListOptionsSheet) {
            ListOptionsBottomSheet(
                listTitle = header.title,
                options = prefs.displayOptions,
                onSelectSort = { viewModel.setSortOption(it) },
                onToggleReverse = { viewModel.setReverseOrder(it) },
                onOpenDisplaySettings = { viewModel.updateDialogs { it.copy(showDisplaySettings = true) } },
                onDismiss = { viewModel.updateDialogs { it.copy(showListOptionsSheet = false) } },
            )
        }

        if (dialogs.showDisplaySettings) {
            DisplaySettingsDialog(
                options = prefs.displayOptions,
                onSetShowFormat = { viewModel.setShowFormatBadge(it) },
                onSetThumbStyle = { viewModel.setThumbnailStyle(it) },
                onSetHideShort = { viewModel.setHideShortClips(it) },
                onDismiss = { viewModel.updateDialogs { it.copy(showDisplaySettings = false) } },
            )
        }

        if (dialogs.showFolderPicker) {
            FolderPickerSheet(
                folders = folders,
                onToggleFolder = { path, enabled -> viewModel.toggleFolderEnabled(path, enabled) },
                onAddSafFolder = {
                    onSuppressAutoBubble()
                    safFolderLauncher.launch(null)
                },
                onRemoveSafFolder = { viewModel.removeSafFolder(it) },
                onImportAudioFiles = {
                    onSuppressAutoBubble()
                    importAudioLauncher.launch(arrayOf("audio/*"))
                },
                onCreateDemoTracks = { viewModel.createDemoTracks() },
                onDismiss = { viewModel.updateDialogs { it.copy(showFolderPicker = false) } },
            )
        }

        if (dialogs.showSleepTimerSheet) {
            SleepTimerBottomSheet(
                state = playback.sleepTimer,
                onStartMinutes = { viewModel.playbackController.startSleepTimerMinutes(it) },
                onEndOfTrack = { viewModel.playbackController.setSleepTimerEndOfTrack() },
                onToggleFadeOut = { viewModel.playbackController.setSleepFadeOut(it) },
                onCancel = { viewModel.playbackController.cancelSleepTimer() },
                onDismiss = { viewModel.updateDialogs { it.copy(showSleepTimerSheet = false) } },
            )
        }

        if (dialogs.showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onConfirm = { name -> viewModel.createPlaylist(name, dialogs.showAddToPlaylistSheet ?: emptyList()) },
                onDismiss = { viewModel.updateDialogs { it.copy(showCreatePlaylistDialog = false) } },
            )
        }

        dialogs.showRenamePlaylist?.let { target ->
            RenamePlaylistDialog(
                playlist = target,
                onConfirm = { newName -> viewModel.renamePlaylist(target.id, newName) },
                onDismiss = { viewModel.updateDialogs { it.copy(showRenamePlaylist = null) } },
            )
        }

        if (dialogs.showThemePickerSheet) {
            ThemeStyleBottomSheet(
                currentStyle = prefs.appThemeStyle,
                currentAnimatedTheme = prefs.animatedThemeStyle,
                backgroundConfig = prefs.backgroundConfig,
                nowPlayingStyle = prefs.nowPlayingStyle,
                onSelectStyle = { viewModel.setAppThemeStyle(it) },
                onSelectAnimatedTheme = { viewModel.setAnimatedThemeStyle(it) },
                onSelectNowPlayingStyle = { viewModel.setNowPlayingStyle(it) },
                onSelectBackgroundPreset = { viewModel.selectBackgroundPreset(it) },
                onPickCustomBackground = launchBackgroundPicker,
                onUpdateBackgroundConfig = { transform -> viewModel.updateBackgroundConfig(transform) },
                onResetBackground = {
                    clearCustomBackgroundFiles(context)
                    viewModel.resetBackgroundConfig()
                },
                onDismiss = { viewModel.updateDialogs { it.copy(showThemePickerSheet = false) } },
            )
        }

        if (dialogs.showSettingsSheet) {
            SettingsBottomSheet(
                currentThemeStyle = prefs.appThemeStyle,
                currentAnimatedTheme = prefs.animatedThemeStyle,
                nowPlayingStyle = prefs.nowPlayingStyle,
                eqEnabled = equalizer.isEnabled,
                sleepTimerActive = playback.sleepTimer.isActive,
                autoFloatingBubble = prefs.autoFloatingBubbleOnExit,
                hasOverlayPermission = hasOverlayPermission,
                performanceConfig = prefs.performanceConfig,
                onSelectAnimatedTheme = { viewModel.setAnimatedThemeStyle(it) },
                onSelectNowPlayingStyle = { viewModel.setNowPlayingStyle(it) },
                onOpenThemesAndBackgrounds = {
                    viewModel.updateDialogs { it.copy(showThemePickerSheet = true) }
                },
                onOpenDisplaySettings = {
                    viewModel.updateDialogs { it.copy(showDisplaySettings = true) }
                },
                onOpenEqualizer = {
                    viewModel.playbackController.setNowPlayingOpen(false)
                    viewModel.selectTab(NavTab.EQUALIZER)
                },
                onOpenSleepTimer = {
                    viewModel.updateDialogs { it.copy(showSleepTimerSheet = true) }
                },
                onOpenLyrics = {
                    if (playback.currentTrack != null) {
                        viewModel.updateDialogs { it.copy(showLyricsSheet = true) }
                    } else {
                        viewModel.showMessage("Reproduce una canción primero para ver su letra")
                    }
                },
                onToggleAutoBubble = { viewModel.setAutoFloatingBubble(it) },
                onCustomizeBubble = { showBubbleCustomizer = true },
                onRequestOverlayPermission = onRequestOverlayPermission,
                onToggleGameMode = { viewModel.setGameModeEnabled(it) },
                onTogglePerformanceMode = { viewModel.setPerformanceModeEnabled(it) },
                onToggleAutoOptimizeOnExit = { viewModel.setAutoOptimizeOnExit(it) },
                onOpenAppBatterySettings = {
                    onSuppressAutoBubble()
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    )
                    runCatching { context.startActivity(intent) }
                },
                onOpenFolders = {
                    viewModel.updateDialogs { it.copy(showFolderPicker = true) }
                },
                onRescanLibrary = { viewModel.rescanLibrary() },
                onOpenMostPlayed = {
                    viewModel.playbackController.setNowPlayingOpen(false)
                    viewModel.openMostPlayedSongs()
                },
                onOpenAiAssistant = { showAiSheet = true },
                onDismiss = { viewModel.updateDialogs { it.copy(showSettingsSheet = false) } },
            )
        }

        if (dialogs.showLyricsSheet) {
            playback.currentTrack?.let { currentTrack ->
                val lyricsPositionMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
                LyricsBottomSheet(
                    track = currentTrack,
                    positionMs = lyricsPositionMs,
                    externalLyrics = externalImportedLyrics,
                    onConsumeExternalLyrics = { externalImportedLyrics = null },
                    onSeekTo = { viewModel.playbackController.seekTo(it) },
                    onImportLocalLrc = {
                        onSuppressAutoBubble()
                        importLrcLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                    },
                    onDismiss = { viewModel.updateDialogs { it.copy(showLyricsSheet = false) } },
                )
            }
        }

        dialogs.showAddToPlaylistSheet?.let { trackIds ->
            AddToPlaylistBottomSheet(
                playlists = playlists,
                trackCount = trackIds.size,
                onSelectPlaylist = { plId -> viewModel.addTracksToPlaylist(plId, trackIds) },
                onCreateNew = {
                    viewModel.updateDialogs { it.copy(showCreatePlaylistDialog = true) }
                },
                onDismiss = { viewModel.updateDialogs { it.copy(showAddToPlaylistSheet = null) } },
            )
        }

        if (showAiSheet) {
            MusicAiBottomSheet(
                assistantState = aiAssistantState,
                playlistState = aiPlaylistState,
                currentTrack = playback.currentTrack,
                trackCount = allRawTracks.size,
                onAskPrompt = { aiViewModel.askAssistant(it) },
                onAnalyzeStats = { aiViewModel.analyzeListeningStats(stats, allRawTracks) },
                onAnalyzeCurrentTrack = {
                    playback.currentTrack?.let { aiViewModel.analyzeCurrentTrack(it) }
                },
                onGeneratePlaylist = { mood -> aiViewModel.generateSmartPlaylist(mood, allRawTracks) },
                onSaveSmartPlaylist = { suggestion ->
                    viewModel.createPlaylist(suggestion.name, suggestion.matchedTrackIds)
                    aiViewModel.clearPlaylistResult()
                    showAiSheet = false
                },
                onRetryAssistant = { aiViewModel.retryLastAssistantPrompt() },
                onRetryPlaylist = { aiViewModel.retryLastPlaylist() },
                onDismiss = { showAiSheet = false },
            )
        }

        if (showBubbleCustomizer) {
            val bubblePosMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
            val progress = if (playback.durationMs > 0L) {
                (bubblePosMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0.65f
            BubbleCustomizerBottomSheet(
                config = prefs.bubbleConfig,
                currentTrack = playback.currentTrack,
                isPlaying = playback.isPlaying,
                progress = progress,
                rhythmReactive = !isLowPowerMode,
                onUpdateConfig = { transform -> viewModel.updateBubbleConfig(transform) },
                onResetConfig = { viewModel.resetBubbleConfig() },
                onDismiss = { showBubbleCustomizer = false },
            )
        }
    }
    }
}
