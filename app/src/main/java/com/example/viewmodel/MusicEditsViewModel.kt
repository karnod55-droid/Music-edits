package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioDecoder
import com.example.audio.AudioDspProcessor
import com.example.audio.AudioEncoders
import com.example.audio.AudioStorageRepository
import com.example.audio.MusicCatalogRepository
import com.example.audio.StudioPlayerController
import com.example.i18n.AppLocalization
import com.example.i18n.LanguagePreferences
import com.example.i18n.StudioStrings
import com.example.model.AppLanguage
import com.example.model.AudioEffectConfig
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.LibraryCategory
import com.example.model.MinusovkaConfig
import com.example.model.PlayerUiState
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.model.StudioDestination
import com.example.model.TrimConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class StudioUiState(
    val currentDestination: StudioDestination = StudioDestination.HOME,
    val selectedSource: SelectedSourceAudio? = null,
    val converterFormat: AudioFormatOption = AudioFormatOption.MP3,
    val converterBitrate: BitrateOption = BitrateOption.K320,
    val trimConfig: TrimConfig = TrimConfig(),
    val effectConfig: AudioEffectConfig = AudioEffectConfig(),
    val minusovkaConfig: MinusovkaConfig = MinusovkaConfig(),
    val mergeQueue: List<SelectedSourceAudio> = emptyList(),
    val mergeSmoothTransition: Boolean = true,
    val mergeFormat: AudioFormatOption = AudioFormatOption.MP3,
    val processingState: ProcessingState = ProcessingState.Idle,
    val savedExports: List<AudioTrackItem> = emptyList(),
    val libraryCategory: LibraryCategory = LibraryCategory.UZBEK,
    val searchQuery: String = "",
    val uzbekTracks: List<AudioTrackItem> = emptyList(),
    val worldTracks: List<AudioTrackItem> = emptyList(),
    val trendingTracks: List<AudioTrackItem> = emptyList(),
    val deviceTracks: List<AudioTrackItem> = emptyList(),
    val isLoadingLibrary: Boolean = false,
    val libraryError: String? = null,
    val downloadingTrackId: String? = null,
    val hasAudioPermission: Boolean = false
)

class MusicEditsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val languagePrefs = LanguagePreferences(appContext)
    private val catalogRepo = MusicCatalogRepository()
    val playerController = StudioPlayerController(appContext, viewModelScope)

    val language: StateFlow<AppLanguage> = languagePrefs.languageFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppLanguage.RU
    )

    val strings: StateFlow<StudioStrings> = language.map { AppLocalization.forLanguage(it) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppLocalization.forLanguage(AppLanguage.RU)
    )

    val playerState: StateFlow<PlayerUiState> = playerController.state

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _announcements = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val announcements: SharedFlow<String> = _announcements.asSharedFlow()

    init {
        refreshSavedExports()
        loadCatalogCategory(LibraryCategory.UZBEK)
    }

    fun cycleLanguage() {
        val next = language.value.next()
        viewModelScope.launch {
            languagePrefs.setLanguage(next)
            val newStrings = AppLocalization.forLanguage(next)
            _announcements.tryEmit(newStrings.langButtonCd)
        }
    }

    fun navigateTo(destination: StudioDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
        if (destination == StudioDestination.LIBRARY) {
            val cat = _uiState.value.libraryCategory
            if (cat == LibraryCategory.UZBEK && _uiState.value.uzbekTracks.isEmpty()) {
                loadCatalogCategory(LibraryCategory.UZBEK)
            } else if (cat == LibraryCategory.WORLD && _uiState.value.worldTracks.isEmpty()) {
                loadCatalogCategory(LibraryCategory.WORLD)
            } else if (cat == LibraryCategory.TRENDING && _uiState.value.trendingTracks.isEmpty()) {
                loadCatalogCategory(LibraryCategory.TRENDING)
            } else if (cat == LibraryCategory.DEVICE) {
                refreshDeviceTracks(_uiState.value.hasAudioPermission)
            }
        }
    }

    fun updateAudioPermission(granted: Boolean) {
        _uiState.update { it.copy(hasAudioPermission = granted) }
        refreshDeviceTracks(granted)
    }

    fun refreshSavedExports() {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = AudioStorageRepository.scanDeviceAudioTracks(appContext, includeAllDeviceMusic = false)
            _uiState.update { it.copy(savedExports = saved) }
        }
    }

    fun refreshDeviceTracks(includeAllDeviceMusic: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val tracks = AudioStorageRepository.scanDeviceAudioTracks(appContext, includeAllDeviceMusic)
            _uiState.update { it.copy(deviceTracks = tracks) }
        }
    }

    fun selectSourceUri(uri: Uri, isVideo: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = AudioDecoder.queryDisplayName(appContext, uri)
            val duration = AudioDecoder.queryDurationMs(appContext, uri).coerceAtLeast(1000L)
            val peaks = AudioDecoder.extractWaveformPeaks(appContext, uri, 68)
            val source = SelectedSourceAudio(
                uri = uri,
                displayName = name,
                durationMs = duration,
                isVideo = isVideo,
                waveformPeaks = peaks
            )
            _uiState.update {
                it.copy(
                    selectedSource = source,
                    trimConfig = TrimConfig(
                        startMs = 0L,
                        endMs = duration,
                        fadeInEnabled = it.trimConfig.fadeInEnabled,
                        fadeOutEnabled = it.trimConfig.fadeOutEnabled,
                        fadeDurationMs = it.trimConfig.fadeDurationMs.coerceAtMost(duration / 3)
                    )
                )
            }
        }
    }

    fun setConverterFormat(format: AudioFormatOption) {
        _uiState.update { it.copy(converterFormat = format) }
    }

    fun setConverterBitrate(bitrate: BitrateOption) {
        _uiState.update { it.copy(converterBitrate = bitrate) }
    }

    fun updateTrimConfig(transform: (TrimConfig) -> TrimConfig) {
        val duration = _uiState.value.selectedSource?.durationMs?.coerceAtLeast(1000L) ?: 60_000L
        _uiState.update { state ->
            val updated = transform(state.trimConfig)
            val clampedStart = updated.startMs.coerceIn(0L, (duration - 500L).coerceAtLeast(0L))
            val clampedEnd = updated.endMs.coerceIn((clampedStart + 500L).coerceAtMost(duration), duration)
            state.copy(
                trimConfig = updated.copy(
                    startMs = clampedStart,
                    endMs = clampedEnd
                )
            )
        }
    }

    fun previewTrimSelection() {
        val src = _uiState.value.selectedSource ?: return
        val cfg = _uiState.value.trimConfig
        playerController.previewSegment(
            uri = src.uri,
            title = src.displayName,
            startMs = cfg.startMs,
            endMs = cfg.endMs,
            totalDurationMs = src.durationMs
        )
    }

    fun updateEffectConfig(transform: (AudioEffectConfig) -> AudioEffectConfig) {
        _uiState.update { it.copy(effectConfig = transform(it.effectConfig)) }
    }

    fun resetEffects() {
        _uiState.update { it.copy(effectConfig = AudioEffectConfig()) }
    }

    fun updateMinusovkaConfig(transform: (MinusovkaConfig) -> MinusovkaConfig) {
        _uiState.update { it.copy(minusovkaConfig = transform(it.minusovkaConfig)) }
    }

    fun addMergeUris(uris: List<Uri>) {
        viewModelScope.launch(Dispatchers.IO) {
            val newItems = uris.map { uri ->
                SelectedSourceAudio(
                    uri = uri,
                    displayName = AudioDecoder.queryDisplayName(appContext, uri),
                    durationMs = AudioDecoder.queryDurationMs(appContext, uri)
                )
            }
            _uiState.update { it.copy(mergeQueue = it.mergeQueue + newItems) }
        }
    }

    fun moveMergeTrack(index: Int, delta: Int) {
        _uiState.update { state ->
            val list = state.mergeQueue.toMutableList()
            val target = index + delta
            if (index in list.indices && target in list.indices) {
                val item = list.removeAt(index)
                list.add(target, item)
            }
            state.copy(mergeQueue = list)
        }
    }

    fun removeMergeTrack(index: Int) {
        _uiState.update { state ->
            val list = state.mergeQueue.toMutableList()
            if (index in list.indices) list.removeAt(index)
            state.copy(mergeQueue = list)
        }
    }

    fun clearMergeQueue() {
        _uiState.update { it.copy(mergeQueue = emptyList()) }
    }

    fun setMergeSmoothTransition(enabled: Boolean) {
        _uiState.update { it.copy(mergeSmoothTransition = enabled) }
    }

    fun setMergeFormat(format: AudioFormatOption) {
        _uiState.update { it.copy(mergeFormat = format) }
    }

    fun clearProcessingState() {
        _uiState.update { it.copy(processingState = ProcessingState.Idle) }
    }

    fun convertSelectedAudio(forceMp3: Boolean = false) {
        val src = _uiState.value.selectedSource ?: return
        val targetFormat = if (forceMp3) AudioFormatOption.MP3 else _uiState.value.converterFormat
        val targetBitrate = _uiState.value.converterBitrate.kbps
        val s = strings.value

        runStudioJob(
            baseName = "${src.displayName.substringBeforeLast('.')}_${targetFormat.extension}",
            format = targetFormat,
            bitrateKbps = targetBitrate
        ) { report ->
            report(0.10f, s.decodingAudio)
            val pcm = AudioDecoder.decodeToPcm(appContext, src.uri) { p ->
                report(0.10f + p * 0.40f, s.decodingAudio)
            }
            pcm
        }
    }

    fun runTrimAndSave() {
        val src = _uiState.value.selectedSource ?: return
        val cfg = _uiState.value.trimConfig
        val fmt = _uiState.value.converterFormat
        val bitrate = _uiState.value.converterBitrate.kbps
        val s = strings.value

        runStudioJob(
            baseName = "${src.displayName.substringBeforeLast('.')}_trim",
            format = fmt,
            bitrateKbps = bitrate
        ) { report ->
            report(0.10f, s.decodingAudio)
            val pcm = AudioDecoder.decodeToPcm(appContext, src.uri) { p ->
                report(0.10f + p * 0.35f, s.decodingAudio)
            }
            report(0.50f, s.applyingDsp)
            AudioDspProcessor.trim(pcm, cfg)
        }
    }

    fun runEffectsAndSave() {
        val src = _uiState.value.selectedSource ?: return
        val cfg = _uiState.value.effectConfig
        val fmt = _uiState.value.converterFormat
        val bitrate = _uiState.value.converterBitrate.kbps
        val s = strings.value

        runStudioJob(
            baseName = "${src.displayName.substringBeforeLast('.')}_fx",
            format = fmt,
            bitrateKbps = bitrate
        ) { report ->
            report(0.08f, s.decodingAudio)
            val pcm = AudioDecoder.decodeToPcm(appContext, src.uri) { p ->
                report(0.08f + p * 0.28f, s.decodingAudio)
            }
            report(0.38f, s.applyingDsp)
            AudioDspProcessor.applyEffects(pcm, cfg) { p ->
                report(0.38f + p * 0.24f, s.applyingDsp)
            }
        }
    }

    fun runMinusovkaAndSave() {
        val src = _uiState.value.selectedSource ?: return
        val cfg = _uiState.value.minusovkaConfig
        val fmt = _uiState.value.converterFormat
        val bitrate = _uiState.value.converterBitrate.kbps
        val s = strings.value

        runStudioJob(
            baseName = "${src.displayName.substringBeforeLast('.')}_minus",
            format = fmt,
            bitrateKbps = bitrate
        ) { report ->
            report(0.08f, s.decodingAudio)
            val pcm = AudioDecoder.decodeToPcm(appContext, src.uri) { p ->
                report(0.08f + p * 0.27f, s.decodingAudio)
            }
            report(0.36f, s.applyingDsp)
            AudioDspProcessor.createMinusovka(pcm, cfg) { p ->
                report(0.36f + p * 0.26f, s.applyingDsp)
            }
        }
    }

    fun runMergeAndSave() {
        val queue = _uiState.value.mergeQueue
        val s = strings.value
        if (queue.size < 2) {
            _uiState.update { it.copy(processingState = ProcessingState.Error(s.needTwoTracksError)) }
            _announcements.tryEmit(s.needTwoTracksError)
            return
        }
        val smooth = _uiState.value.mergeSmoothTransition
        val fmt = _uiState.value.mergeFormat
        val bitrate = _uiState.value.converterBitrate.kbps

        runStudioJob(
            baseName = "Merged_Mix_${System.currentTimeMillis() % 10000}",
            format = fmt,
            bitrateKbps = bitrate
        ) { report ->
            val buffers = queue.mapIndexed { idx, item ->
                val base = 0.05f + (idx.toFloat() / queue.size.toFloat()) * 0.45f
                report(base, "${s.decodingAudio} (${idx + 1}/${queue.size})")
                AudioDecoder.decodeToPcm(appContext, item.uri)
            }
            report(0.55f, s.applyingDsp)
            AudioDspProcessor.mergeTracks(buffers, smoothTransition = smooth)
        }
    }

    private fun runStudioJob(
        baseName: String,
        format: AudioFormatOption,
        bitrateKbps: Int,
        producePcm: suspend (report: (Float, String) -> Unit) -> com.example.audio.PcmAudioBuffer
    ) {
        val s = strings.value
        viewModelScope.launch(Dispatchers.IO) {
            val tempOut = File(appContext.cacheDir, "render_${System.currentTimeMillis()}.${format.extension}")
            try {
                val report: (Float, String) -> Unit = { progress, msg ->
                    _uiState.update {
                        it.copy(processingState = ProcessingState.Working(progress.coerceIn(0f, 1f), msg))
                    }
                }
                val pcm = producePcm(report)
                report(0.64f, "${s.encodingFormat} (${format.label})")
                AudioEncoders.encode(
                    context = appContext,
                    pcm = pcm,
                    format = format,
                    bitrateKbps = bitrateKbps,
                    outFile = tempOut
                ) { p ->
                    report(0.64f + p * 0.28f, "${s.encodingFormat} (${format.label})")
                }
                report(0.94f, s.savingToFolder)
                val savedTrack = AudioStorageRepository.saveToKarnodAudio(
                    context = appContext,
                    sourceTempFile = tempOut,
                    baseFileName = baseName,
                    format = format,
                    durationMs = pcm.durationMs
                )
                refreshSavedExports()
                refreshDeviceTracks(_uiState.value.hasAudioPermission)
                val successMsg = "${s.savedSuccessPrefix} ${savedTrack.title}.${format.extension}"
                _uiState.update {
                    it.copy(processingState = ProcessingState.Success(savedTrack, successMsg))
                }
                _announcements.tryEmit(successMsg)
            } catch (e: Exception) {
                val errMsg = "${s.errorPrefix} ${e.localizedMessage ?: "Unknown error"}"
                _uiState.update { it.copy(processingState = ProcessingState.Error(errMsg)) }
                _announcements.tryEmit(errMsg)
            } finally {
                runCatching { tempOut.delete() }
            }
        }
    }

    // --- Music Library Explorer ---

    fun selectLibraryCategory(category: LibraryCategory) {
        _uiState.update { it.copy(libraryCategory = category, libraryError = null) }
        when (category) {
            LibraryCategory.UZBEK -> if (_uiState.value.uzbekTracks.isEmpty()) loadCatalogCategory(LibraryCategory.UZBEK)
            LibraryCategory.WORLD -> if (_uiState.value.worldTracks.isEmpty()) loadCatalogCategory(LibraryCategory.WORLD)
            LibraryCategory.TRENDING -> if (_uiState.value.trendingTracks.isEmpty()) loadCatalogCategory(LibraryCategory.TRENDING)
            LibraryCategory.DEVICE -> refreshDeviceTracks(_uiState.value.hasAudioPermission)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun executeLibrarySearch(customQuery: String? = null) {
        val q = customQuery ?: _uiState.value.searchQuery
        if (customQuery != null) {
            _uiState.update { it.copy(searchQuery = customQuery) }
        }
        val cat = _uiState.value.libraryCategory
        if (cat == LibraryCategory.DEVICE) {
            refreshDeviceTracks(_uiState.value.hasAudioPermission)
        } else {
            loadCatalogCategory(cat, q)
        }
    }

    fun loadCatalogCategory(category: LibraryCategory, query: String = "") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLibrary = true, libraryError = null) }
            try {
                val tracks = when (category) {
                    LibraryCategory.UZBEK -> catalogRepo.fetchUzbekTracks(query)
                    LibraryCategory.WORLD -> catalogRepo.fetchWorldTracks(query)
                    LibraryCategory.TRENDING -> catalogRepo.fetchTrendingTracks(query)
                    LibraryCategory.DEVICE -> withContext(Dispatchers.IO) {
                        AudioStorageRepository.scanDeviceAudioTracks(appContext, _uiState.value.hasAudioPermission)
                    }
                }
                _uiState.update { state ->
                    when (category) {
                        LibraryCategory.UZBEK -> state.copy(uzbekTracks = tracks, isLoadingLibrary = false)
                        LibraryCategory.WORLD -> state.copy(worldTracks = tracks, isLoadingLibrary = false)
                        LibraryCategory.TRENDING -> state.copy(trendingTracks = tracks, isLoadingLibrary = false)
                        LibraryCategory.DEVICE -> state.copy(deviceTracks = tracks, isLoadingLibrary = false)
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoadingLibrary = false, libraryError = e.localizedMessage ?: "Network error")
                }
            }
        }
    }

    fun downloadTrackToKarnodFolder(track: AudioTrackItem) {
        val s = strings.value
        if (track.localUri != null) {
            _announcements.tryEmit("${s.savedSuccessPrefix} ${track.title}")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(downloadingTrackId = track.id) }
            try {
                val tempFile = catalogRepo.downloadToTempFile(appContext, track)
                val fmt = catalogRepo.inferFormatOption(tempFile)
                val saved = AudioStorageRepository.saveToKarnodAudio(
                    context = appContext,
                    sourceTempFile = tempFile,
                    baseFileName = "${track.artist} - ${track.title}",
                    format = fmt,
                    durationMs = track.durationMs
                )
                runCatching { tempFile.delete() }
                refreshSavedExports()
                refreshDeviceTracks(_uiState.value.hasAudioPermission)
                val msg = "${s.downloadedAnnouncement}: ${saved.title}.${fmt.extension}"
                _uiState.update {
                    it.copy(
                        downloadingTrackId = null,
                        processingState = ProcessingState.Success(saved, msg)
                    )
                }
                _announcements.tryEmit(msg)
            } catch (e: Exception) {
                val err = "${s.errorPrefix} ${e.localizedMessage ?: "Download failed"}"
                _uiState.update {
                    it.copy(
                        downloadingTrackId = null,
                        processingState = ProcessingState.Error(err)
                    )
                }
                _announcements.tryEmit(err)
            }
        }
    }

    /**
     * Sends any local or online track straight into Trimmer, Minusovka, Effects, or Converter!
     * Online tracks are downloaded seamlessly to cache first.
     */
    fun sendTrackToStudioTool(track: AudioTrackItem, destination: StudioDestination) {
        val s = strings.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val localUri = if (track.localUri != null) {
                    track.localUri
                } else {
                    _uiState.update {
                        it.copy(processingState = ProcessingState.Working(0.35f, s.downloadingMessage))
                    }
                    val cached = catalogRepo.downloadToTempFile(appContext, track) { p ->
                        _uiState.update {
                            it.copy(processingState = ProcessingState.Working(0.1f + p * 0.8f, s.downloadingMessage))
                        }
                    }
                    Uri.fromFile(cached)
                }
                val dur = AudioDecoder.queryDurationMs(appContext, localUri).takeIf { it > 0 }
                    ?: track.durationMs.coerceAtLeast(1000L)
                val peaks = AudioDecoder.extractWaveformPeaks(appContext, localUri, 68)
                val source = SelectedSourceAudio(
                    uri = localUri,
                    displayName = "${track.artist} - ${track.title}",
                    durationMs = dur,
                    isVideo = false,
                    waveformPeaks = peaks
                )
                _uiState.update {
                    it.copy(
                        selectedSource = source,
                        trimConfig = TrimConfig(startMs = 0L, endMs = dur),
                        processingState = ProcessingState.Idle,
                        currentDestination = destination
                    )
                }
            } catch (e: Exception) {
                val err = "${s.errorPrefix} ${e.localizedMessage ?: "Failed to load track"}"
                _uiState.update { it.copy(processingState = ProcessingState.Error(err)) }
                _announcements.tryEmit(err)
            }
        }
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }
}
