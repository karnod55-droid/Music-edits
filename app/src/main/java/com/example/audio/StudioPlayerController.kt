package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.AudioTrackItem
import com.example.model.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StudioPlayerController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var previewEndMs: Long? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val dur = exoPlayer.duration.takeIf { it > 0 } ?: _state.value.durationMs
                _state.update {
                    it.copy(
                        isBuffering = buffering,
                        durationMs = dur,
                        isPlaying = exoPlayer.isPlaying
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    previewEndMs = null
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Playback error"
                    )
                }
            }
        })
    }

    fun playTrack(track: AudioTrackItem) {
        previewEndMs = null
        val uri = track.localUri ?: Uri.parse(track.mediaUri)
        _state.update {
            it.copy(
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs.coerceAtLeast(1L),
                isBuffering = true,
                errorMessage = null
            )
        }
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    fun previewSegment(uri: Uri, title: String, startMs: Long, endMs: Long, totalDurationMs: Long) {
        previewEndMs = endMs
        val previewTrack = AudioTrackItem(
            id = "preview_${uri.hashCode()}",
            title = title,
            artist = "Preview",
            durationMs = totalDurationMs,
            mediaUri = uri.toString(),
            localUri = uri
        )
        _state.update {
            it.copy(
                currentTrack = previewTrack,
                positionMs = startMs,
                durationMs = totalDurationMs.coerceAtLeast(1L),
                isBuffering = true,
                errorMessage = null
            )
        }
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.seekTo(startMs.coerceAtLeast(0L))
        exoPlayer.play()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE && _state.value.currentTrack != null) {
                playTrack(_state.value.currentTrack!!)
            } else {
                exoPlayer.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = exoPlayer.duration.takeIf { it > 0 } ?: _state.value.durationMs
        val clamped = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        exoPlayer.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun rewind10s() {
        seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
    }

    fun forward10s() {
        val duration = exoPlayer.duration.takeIf { it > 0 } ?: _state.value.durationMs
        seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(duration))
    }

    fun stopAndClear() {
        stopTicker()
        previewEndMs = null
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _state.value = PlayerUiState()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0 } ?: _state.value.durationMs
                _state.update { it.copy(positionMs = pos, durationMs = dur) }
                val limitEnd = previewEndMs
                if (limitEnd != null && pos >= limitEnd) {
                    exoPlayer.pause()
                    previewEndMs = null
                }
                delay(200L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun release() {
        stopTicker()
        exoPlayer.release()
    }
}
