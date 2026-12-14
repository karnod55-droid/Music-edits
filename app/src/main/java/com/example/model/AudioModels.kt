package com.example.model

import android.net.Uri

enum class AppLanguage(val code: String, val shortLabel: String, val nativeName: String) {
    RU("ru", "RU", "Русский"),
    UZ("uz", "UZ", "O'zbekcha"),
    EN("en", "EN", "English");

    fun next(): AppLanguage = when (this) {
        RU -> UZ
        UZ -> EN
        EN -> RU
    }
}

enum class AudioFormatOption(
    val label: String,
    val extension: String,
    val mimeType: String,
    val supportsBitrate: Boolean
) {
    MP3("MP3", "mp3", "audio/mpeg", true),
    WAV("WAV", "wav", "audio/wav", false),
    FLAC("FLAC", "flac", "audio/flac", false),
    AAC("AAC", "aac", "audio/aac", true),
    M4A("M4A", "m4a", "audio/mp4", true),
    OGG("OGG", "ogg", "audio/ogg", true),
    OPUS("OPUS", "opus", "audio/opus", true)
}

enum class BitrateOption(val kbps: Int, val label: String) {
    K128(128, "128 kbps"),
    K192(192, "192 kbps"),
    K256(256, "256 kbps"),
    K320(320, "320 kbps")
}

enum class TrackSourceType {
    ONLINE_UZBEK,
    ONLINE_WORLD,
    ONLINE_TRENDING,
    LOCAL_DEVICE,
    STUDIO_SAVED
}

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val mediaUri: String,
    val localUri: Uri? = null,
    val artworkUrl: String? = null,
    val sourceType: TrackSourceType = TrackSourceType.LOCAL_DEVICE,
    val sizeBytes: Long = 0L,
    val formatTag: String = "MP3",
    val isFullLength: Boolean = true
)

data class TrimConfig(
    val startMs: Long = 0L,
    val endMs: Long = 30_000L,
    val fadeInEnabled: Boolean = true,
    val fadeOutEnabled: Boolean = true,
    val fadeDurationMs: Long = 2000L
)

data class AudioEffectConfig(
    val echoEnabled: Boolean = false,
    val echoDelayMs: Int = 260,
    val echoDecay: Float = 0.42f,
    val speedRatio: Float = 1.0f,
    val pitchSemitones: Float = 0f,
    val gainDb: Float = 0f
)

enum class VocalRemovalMode {
    STANDARD_KARAOKE,
    DEEP_MINUSOVKA,
    BASS_PRESERVE
}

data class MinusovkaConfig(
    val mode: VocalRemovalMode = VocalRemovalMode.BASS_PRESERVE,
    val strength: Float = 1.0f,
    val bassBoostDb: Float = 1.5f
)

data class SelectedSourceAudio(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long = 0L,
    val isVideo: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
)

enum class StudioDestination {
    HOME,
    CONVERTER,
    TRIMMER,
    EFFECTS,
    MINUSOVKA,
    MERGER,
    LIBRARY
}

sealed interface ProcessingState {
    data object Idle : ProcessingState
    data class Working(val progress: Float, val statusMessage: String) : ProcessingState
    data class Success(val track: AudioTrackItem, val message: String) : ProcessingState
    data class Error(val message: String) : ProcessingState
}

data class PlayerUiState(
    val currentTrack: AudioTrackItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

enum class LibraryCategory {
    UZBEK,
    WORLD,
    TRENDING,
    DEVICE
}

fun formatTimeMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
