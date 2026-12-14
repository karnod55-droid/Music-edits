package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class PcmAudioBuffer(
    val samples: ShortArray,
    val sampleRate: Int,
    val channels: Int
) {
    val frameCount: Int get() = if (channels > 0) samples.size / channels else 0
    val durationMs: Long
        get() = if (sampleRate > 0) (frameCount.toLong() * 1000L) / sampleRate.toLong() else 0L
}

object AudioDecoder {

    fun queryDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            return uri.lastPathSegment ?: "audio_track"
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "audio_track"
    }

    fun queryDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Decodes any audio track (including audio streams embedded inside video files like MP4/MKV/MOV/WEBM)
     * into 16-bit interleaved PCM.
     */
    fun decodeToPcm(
        context: Context,
        uri: Uri,
        maxDurationMs: Long = 10L * 60L * 1000L, // 10 min safety cap to avoid OOM
        onProgress: (Float) -> Unit = {}
    ): PcmAudioBuffer {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) {
                throw IllegalStateException("No audio track found in selected file")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val totalDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                queryDurationMs(context, uri) * 1000L
            }.coerceAtLeast(1L)

            val codec = MediaCodec.createDecoderByType(mime)
            val pcmBytes = ByteArrayOutputStream(256 * 1024)
            try {
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                val maxBytes = ((sampleRate.toLong() * channels * 2L * maxDurationMs) / 1000L)
                    .coerceIn(2L * 1024L * 1024L, 120L * 1024L * 1024L)

                while (!sawOutputEos) {
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inputBuffer = codec.getInputBuffer(inIdx)
                            if (inputBuffer != null) {
                                val sampleSize = extractor.readSampleData(inputBuffer, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    val presentationTimeUs = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, presentationTimeUs, 0)
                                    extractor.advance()
                                    val frac = (presentationTimeUs.toFloat() / totalDurationUs.toFloat()).coerceIn(0f, 1f)
                                    onProgress(frac)
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val chunk = ByteArray(bufferInfo.size)
                                outBuf.get(chunk)
                                if (pcmBytes.size() + chunk.size <= maxBytes) {
                                    pcmBytes.write(chunk)
                                } else {
                                    sawOutputEos = true
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFormat = codec.outputFormat
                            if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            val raw = pcmBytes.toByteArray()
            val shortCount = raw.size / 2
            val samples = ShortArray(shortCount)
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
            onProgress(1f)
            return PcmAudioBuffer(
                samples = samples,
                sampleRate = sampleRate,
                channels = channels.coerceIn(1, 2)
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Quickly extracts normalized amplitude peaks (0f..1f) for rendering the waveform scrubber.
     */
    fun extractWaveformPeaks(context: Context, uri: Uri, bucketCount: Int = 72): List<Float> {
        return runCatching {
            val buffer = decodeToPcm(context, uri, maxDurationMs = 90_000L)
            computeWaveformPeaks(buffer.samples, bucketCount)
        }.getOrElse {
            List(bucketCount) { i ->
                val phase = i.toFloat() / bucketCount.toFloat()
                (0.25f + 0.55f * kotlin.math.sin(phase * 18f).let { abs(it) }).coerceIn(0.15f, 0.95f)
            }
        }
    }

    fun computeWaveformPeaks(samples: ShortArray, bucketCount: Int = 72): List<Float> {
        if (samples.isEmpty() || bucketCount <= 0) return List(max(1, bucketCount)) { 0.2f }
        val step = max(1, samples.size / bucketCount)
        val peaks = FloatArray(bucketCount)
        var maxPeak = 1f
        for (b in 0 until bucketCount) {
            val start = b * step
            val end = min(samples.size, start + step)
            var peak = 0
            var i = start
            while (i < end) {
                val v = abs(samples[i].toInt())
                if (v > peak) peak = v
                i += max(1, step / 64)
            }
            peaks[b] = peak.toFloat()
            if (peaks[b] > maxPeak) maxPeak = peaks[b]
        }
        return peaks.map { (it / maxPeak).coerceIn(0.08f, 1.0f) }
    }
}
