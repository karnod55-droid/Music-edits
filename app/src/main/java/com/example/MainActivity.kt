package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.StudioStrings
import com.example.model.LibraryCategory
import com.example.model.StudioDestination
import com.example.ui.components.ObsidianTopBar
import com.example.ui.components.StudioMiniPlayer
import com.example.ui.screens.ConverterScreen
import com.example.ui.screens.EffectsScreen
import com.example.ui.screens.HomeStudioScreen
import com.example.ui.screens.MergerScreen
import com.example.ui.screens.MinusovkaScreen
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.TrimmerScreen
import com.example.ui.theme.AquamarineDeep
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.MusicEditsTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioGold
import com.example.viewmodel.MusicEditsViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MusicEditsTheme {
                MusicEditsApp(onExitApp = { finish() })
            }
        }
    }
}

@Composable
private fun MusicEditsApp(
    onExitApp: () -> Unit,
    viewModel: MusicEditsViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings by viewModel.strings.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    // Check existing READ_MEDIA_AUDIO permission on startup
    LaunchedEffect(Unit) {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        viewModel.updateAudioPermission(granted)
    }

    // TalkBack / Jieshuo voice announcements & Snackbar feedback
    LaunchedEffect(Unit) {
        viewModel.announcements.collect { msg ->
            @Suppress("DEPRECATION")
            view.announceForAccessibility(msg)
            scope.launch { snackbarHostState.showSnackbar(msg) }
        }
    }

    // Zero-permission pickers (SAF OpenDocument & Android Photo Picker for videos)
    val singleAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.selectSourceUri(uri, isVideo = false)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.selectSourceUri(uri, isVideo = true)
        }
    }

    val multiAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addMergeUris(uris)
        }
    }

    val deviceAudioImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.selectSourceUri(uri, isVideo = false)
            viewModel.navigateTo(StudioDestination.TRIMMER)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateAudioPermission(granted)
    }

    // Double-Back-to-Exit safety with TalkBack / Jieshuo spoken announcement
    var lastBackPressedAt by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = true) {
        if (uiState.currentDestination != StudioDestination.HOME) {
            viewModel.navigateTo(StudioDestination.HOME)
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressedAt <= 2200L) {
                onExitApp()
            } else {
                lastBackPressedAt = now
                @Suppress("DEPRECATION")
                view.announceForAccessibility(strings.exitAnnouncement)
                scope.launch { snackbarHostState.showSnackbar(strings.backAgainToExit) }
            }
        }
    }

    val isEditorGroup = uiState.currentDestination in listOf(
        StudioDestination.TRIMMER,
        StudioDestination.EFFECTS,
        StudioDestination.MINUSOVKA,
        StudioDestination.MERGER
    )

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                ObsidianTopBar(
                    strings = strings,
                    currentLanguage = language,
                    isPlaying = playerState.isPlaying,
                    onCycleLanguage = { viewModel.cycleLanguage() },
                    onOpenTelegram = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/karnod55"))
                            context.startActivity(intent)
                        }
                    }
                )
                if (isEditorGroup) {
                    EditorSubToolBar(
                        current = uiState.currentDestination,
                        strings = strings,
                        onSelect = { viewModel.navigateTo(it) }
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .navigationBarsPadding()
            ) {
                if (playerState.currentTrack != null) {
                    StudioMiniPlayer(
                        playerState = playerState,
                        strings = strings,
                        onRewind10 = { viewModel.playerController.rewind10s() },
                        onTogglePlay = { viewModel.playerController.togglePlayPause() },
                        onForward10 = { viewModel.playerController.forward10s() },
                        onSeek = { ms -> viewModel.playerController.seekTo(ms) },
                        onClose = { viewModel.playerController.stopAndClear() }
                    )
                }

                NavigationBar(
                    containerColor = ObsidianSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    NavigationBarItem(
                        selected = uiState.currentDestination == StudioDestination.HOME,
                        onClick = { viewModel.navigateTo(StudioDestination.HOME) },
                        modifier = Modifier.testTag("nav_home"),
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentDestination == StudioDestination.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = strings.navHome
                            )
                        },
                        label = { Text(strings.navHome, maxLines = 1) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = uiState.currentDestination == StudioDestination.CONVERTER,
                        onClick = { viewModel.navigateTo(StudioDestination.CONVERTER) },
                        modifier = Modifier.testTag("nav_convert"),
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentDestination == StudioDestination.CONVERTER) Icons.Filled.SwapHoriz else Icons.Outlined.SwapHoriz,
                                contentDescription = strings.navConvert
                            )
                        },
                        label = { Text(strings.navConvert, maxLines = 1) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = isEditorGroup,
                        onClick = {
                            if (!isEditorGroup) viewModel.navigateTo(StudioDestination.TRIMMER)
                        },
                        modifier = Modifier.testTag("nav_edit"),
                        icon = {
                            Icon(
                                imageVector = if (isEditorGroup) Icons.Filled.ContentCut else Icons.Outlined.ContentCut,
                                contentDescription = strings.navEdit
                            )
                        },
                        label = { Text(strings.navEdit, maxLines = 1) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = uiState.currentDestination == StudioDestination.LIBRARY,
                        onClick = { viewModel.navigateTo(StudioDestination.LIBRARY) },
                        modifier = Modifier.testTag("nav_library"),
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentDestination == StudioDestination.LIBRARY) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic,
                                contentDescription = strings.navLibrary
                            )
                        },
                        label = { Text(strings.navLibrary, maxLines = 1) },
                        colors = navItemColors()
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                when (uiState.currentDestination) {
                    StudioDestination.HOME -> HomeStudioScreen(
                        strings = strings,
                        isPlaying = playerState.isPlaying,
                        savedExports = uiState.savedExports,
                        onNavigate = { viewModel.navigateTo(it) },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onSendToTool = { track, dest -> viewModel.sendTrackToStudioTool(track, dest) }
                    )

                    StudioDestination.CONVERTER -> ConverterScreen(
                        strings = strings,
                        source = uiState.selectedSource,
                        selectedFormat = uiState.converterFormat,
                        selectedBitrate = uiState.converterBitrate,
                        processingState = uiState.processingState,
                        onPickAudio = { singleAudioPicker.launch(arrayOf("audio/*")) },
                        onPickVideo = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onSelectFormat = { viewModel.setConverterFormat(it) },
                        onSelectBitrate = { viewModel.setConverterBitrate(it) },
                        onExtractVideoMp3 = { viewModel.convertSelectedAudio(forceMp3 = true) },
                        onConvertAudio = { viewModel.convertSelectedAudio(forceMp3 = false) },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onDismissStatus = { viewModel.clearProcessingState() }
                    )

                    StudioDestination.TRIMMER -> TrimmerScreen(
                        strings = strings,
                        source = uiState.selectedSource,
                        trimConfig = uiState.trimConfig,
                        selectedFormat = uiState.converterFormat,
                        selectedBitrate = uiState.converterBitrate,
                        processingState = uiState.processingState,
                        onPickAudio = { singleAudioPicker.launch(arrayOf("audio/*")) },
                        onUpdateTrim = { viewModel.updateTrimConfig(it) },
                        onPreviewSelection = { viewModel.previewTrimSelection() },
                        onSelectFormat = { viewModel.setConverterFormat(it) },
                        onSelectBitrate = { viewModel.setConverterBitrate(it) },
                        onTrimAndSave = { viewModel.runTrimAndSave() },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onDismissStatus = { viewModel.clearProcessingState() }
                    )

                    StudioDestination.EFFECTS -> EffectsScreen(
                        strings = strings,
                        source = uiState.selectedSource,
                        config = uiState.effectConfig,
                        selectedFormat = uiState.converterFormat,
                        selectedBitrate = uiState.converterBitrate,
                        processingState = uiState.processingState,
                        onPickAudio = { singleAudioPicker.launch(arrayOf("audio/*")) },
                        onUpdateConfig = { viewModel.updateEffectConfig(it) },
                        onReset = { viewModel.resetEffects() },
                        onSelectFormat = { viewModel.setConverterFormat(it) },
                        onSelectBitrate = { viewModel.setConverterBitrate(it) },
                        onApplyAndSave = { viewModel.runEffectsAndSave() },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onDismissStatus = { viewModel.clearProcessingState() }
                    )

                    StudioDestination.MINUSOVKA -> MinusovkaScreen(
                        strings = strings,
                        source = uiState.selectedSource,
                        config = uiState.minusovkaConfig,
                        selectedFormat = uiState.converterFormat,
                        selectedBitrate = uiState.converterBitrate,
                        processingState = uiState.processingState,
                        onPickAudio = { singleAudioPicker.launch(arrayOf("audio/*")) },
                        onUpdateConfig = { viewModel.updateMinusovkaConfig(it) },
                        onSelectFormat = { viewModel.setConverterFormat(it) },
                        onSelectBitrate = { viewModel.setConverterBitrate(it) },
                        onCreateMinusovka = { viewModel.runMinusovkaAndSave() },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onDismissStatus = { viewModel.clearProcessingState() }
                    )

                    StudioDestination.MERGER -> MergerScreen(
                        strings = strings,
                        queue = uiState.mergeQueue,
                        smoothTransition = uiState.mergeSmoothTransition,
                        selectedFormat = uiState.mergeFormat,
                        selectedBitrate = uiState.converterBitrate,
                        processingState = uiState.processingState,
                        onAddTracks = { multiAudioPicker.launch(arrayOf("audio/*")) },
                        onMoveTrack = { idx, delta -> viewModel.moveMergeTrack(idx, delta) },
                        onRemoveTrack = { idx -> viewModel.removeMergeTrack(idx) },
                        onClearQueue = { viewModel.clearMergeQueue() },
                        onToggleSmooth = { viewModel.setMergeSmoothTransition(it) },
                        onSelectFormat = { viewModel.setMergeFormat(it) },
                        onSelectBitrate = { viewModel.setConverterBitrate(it) },
                        onMergeAndSave = { viewModel.runMergeAndSave() },
                        onPlayTrack = { viewModel.playerController.playTrack(it) },
                        onDismissStatus = { viewModel.clearProcessingState() }
                    )

                    StudioDestination.LIBRARY -> {
                        val activeList = when (uiState.libraryCategory) {
                            LibraryCategory.UZBEK -> uiState.uzbekTracks
                            LibraryCategory.WORLD -> uiState.worldTracks
                            LibraryCategory.TRENDING -> uiState.trendingTracks
                            LibraryCategory.DEVICE -> uiState.deviceTracks
                        }
                        MusicLibraryScreen(
                            strings = strings,
                            category = uiState.libraryCategory,
                            searchQuery = uiState.searchQuery,
                            tracks = activeList,
                            isLoading = uiState.isLoadingLibrary,
                            errorMessage = uiState.libraryError,
                            downloadingTrackId = uiState.downloadingTrackId,
                            hasAudioPermission = uiState.hasAudioPermission,
                            playerState = playerState,
                            processingState = uiState.processingState,
                            onSelectCategory = { viewModel.selectLibraryCategory(it) },
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            onExecuteSearch = { viewModel.executeLibrarySearch(it) },
                            onRequestAudioPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    audioPermissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
                                }
                            },
                            onPickFromFiles = { deviceAudioImportPicker.launch(arrayOf("audio/*")) },
                            onPlayTrack = { track ->
                                if (playerState.currentTrack?.id == track.id) {
                                    viewModel.playerController.togglePlayPause()
                                } else {
                                    viewModel.playerController.playTrack(track)
                                }
                            },
                            onDownloadTrack = { viewModel.downloadTrackToKarnodFolder(it) },
                            onSendToTool = { track, dest -> viewModel.sendTrackToStudioTool(track, dest) },
                            onDismissStatus = { viewModel.clearProcessingState() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSubToolBar(
    current: StudioDestination,
    strings: StudioStrings,
    onSelect: (StudioDestination) -> Unit
) {
    val tabs = listOf(
        StudioDestination.TRIMMER to strings.toolTrimmerTitle,
        StudioDestination.EFFECTS to strings.toolEffectsTitle,
        StudioDestination.MINUSOVKA to strings.toolMinusovkaTitle,
        StudioDestination.MERGER to strings.toolMergerTitle
    )
    Surface(
        color = ObsidianSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { (dest, label) ->
                val selected = dest == current
                Surface(
                    color = if (selected) StudioGold else ObsidianCardHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (selected) StudioGold else ObsidianBorder),
                    modifier = Modifier
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(dest) }
                        .testTag("editor_tab_${dest.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ObsidianVoid else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = AquamarineGlow,
    selectedTextColor = AquamarineGlow,
    indicatorColor = AquamarineDeep,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)
