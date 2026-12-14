package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import com.example.model.AudioFormatOption
import de.sciss.jump3r.Main as Jump3rMain
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

object AudioEncoders {

    fun encode(
        context: Context,
        pcm: PcmAudioBuffer,
        format: AudioFormatOption,
        bitrateKbps: Int,
        outFile: File,
        onProgress: (Float) -> Unit = {}
    ) {
        when (format) {
            AudioFormatOption.WAV -> encodeWav(pcm, outFile, onProgress)
            AudioFormatOption.MP3 -> encodeMp3(context, pcm, bitrateKbps, outFile, onProgress)
            AudioFormatOption.FLAC -> encodeFlac(pcm, outFile, onProgress)
            AudioFormatOption.AAC -> encodeAacAdts(pcm, bitrateKbps, outFile, onProgress)
            AudioFormatOption.M4A -> encodeM4a(pcm, bitrateKbps, outFile, onProgress)
            AudioFormatOption.OGG,
            AudioFormatOption.OPUS -> encodeOggOpus(pcm, bitrateKbps, outFile, onProgress)
        }
    }

    fun encodeWav(pcm: PcmAudioBuffer, outFile: File, onProgress: (Float) -> Unit = {}) {
        val dataSize = pcm.samples.size * 2
        val byteRate = pcm.sampleRate * pcm.channels * 2
        val blockAlign = pcm.channels * 2

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(pcm.channels.toShort())
            putInt(pcm.sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        BufferedOutputStream(FileOutputStream(outFile), 65536).use { out ->
            out.write(header)
            val chunkSamples = 16384
            val byteBuf = ByteArray(chunkSamples * 2)
            var offset = 0
            while (offset < pcm.samples.size) {
                val count = min(chunkSamples, pcm.samples.size - offset)
                for (i in 0 until count) {
                    val s = pcm.samples[offset + i].toInt()
                    byteBuf[i * 2] = (s and 0xFF).toByte()
                    byteBuf[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                }
                out.write(byteBuf, 0, count * 2)
                offset += count
                onProgress((offset.toFloat() / pcm.samples.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
            }
        }
        onProgress(1f)
    }

    private fun encodeMp3(
        context: Context,
        pcm: PcmAudioBuffer,
        bitrateKbps: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val tempWav = File(context.cacheDir, "tmp_lame_${System.currentTimeMillis()}.wav")
        try {
            // Standardize sample rate to 44100 Hz for optimal LAME compatibility
            val normalized = if (pcm.sampleRate in listOf(32000, 44100, 48000)) {
                pcm
            } else {
                AudioDspProcessor.normalizeFormat(pcm, 44100, pcm.channels.coerceIn(1, 2))
            }
            encodeWav(normalized, tempWav) { p -> onProgress(p * 0.25f) }

            val args = arrayOf(
                "--silent",
                "-b", bitrateKbps.coerceIn(128, 320).toString(),
                "-q", "5",
                tempWav.absolutePath,
                outFile.absolutePath
            )
            val exitCode = Jump3rMain().run(args)
            if (exitCode != 0 || !outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("MP3 LAME encoder returned exit code $exitCode")
            }
            onProgress(1f)
        } finally {
            runCatching { tempWav.delete() }
        }
    }

    /**
     * Pure-Kotlin spec-compliant lossless FLAC stream encoder (fLaC magic + STREAMINFO + Verbatim subframes + CRC-8/CRC-16).
     */
    private fun encodeFlac(pcm: PcmAudioBuffer, outFile: File, onProgress: (Float) -> Unit) {
        val blockSize = 4096
        val channels = pcm.channels.coerceIn(1, 2)
        val sampleRate = pcm.sampleRate.coerceIn(8000, 96000)
        val totalFrames = pcm.frameCount.toLong()

        BufferedOutputStream(FileOutputStream(outFile), 65536).use { out ->
            // 1. Magic "fLaC"
            out.write("fLaC".toByteArray(Charsets.US_ASCII))

            // 2. Last metadata block header: isLast=1, type=0 (STREAMINFO), length=34
            out.write(0x80)
            out.write(0x00)
            out.write(0x00)
            out.write(34)

            // 3. STREAMINFO (34 bytes)
            val info = ByteArray(34)
            info[0] = ((blockSize shr 8) and 0xFF).toByte()
            info[1] = (blockSize and 0xFF).toByte()
            info[2] = ((blockSize shr 8) and 0xFF).toByte()
            info[3] = (blockSize and 0xFF).toByte()
            // min/max frame size = 0 (bytes 4..9)
            // Sample rate (20 bits), channels-1 (3 bits), bps-1 (5 bits = 15), total samples (36 bits)
            val sr = sampleRate.toLong()
            val chMinus1 = (channels - 1).toLong()
            val bpsMinus1 = 15L // 16-bit
            info[10] = ((sr shr 12) and 0xFF).toByte()
            info[11] = ((sr shr 4) and 0xFF).toByte()
            info[12] = (((sr and 0xF) shl 4) or (chMinus1 shl 1) or ((bpsMinus1 shr 4) and 0x1)).toByte()
            info[13] = (((bpsMinus1 and 0xF) shl 4) or ((totalFrames shr 32) and 0xF)).toByte()
            info[14] = ((totalFrames shr 24) and 0xFF).toByte()
            info[15] = ((totalFrames shr 16) and 0xFF).toByte()
            info[16] = ((totalFrames shr 8) and 0xFF).toByte()
            info[17] = (totalFrames and 0xFF).toByte()
            // MD5 = 0 (bytes 18..33, optional per FLAC spec)
            out.write(info)

            // 4. Write verbatim FLAC frames
            var frameNumber = 0L
            var posFrame = 0
            while (posFrame < pcm.frameCount) {
                val curBlock = min(blockSize, pcm.frameCount - posFrame)
                val frameBytes = buildFlacVerbatimFrame(
                    pcm = pcm,
                    startFrame = posFrame,
                    blockFrames = curBlock,
                    frameNumber = frameNumber,
                    sampleRate = sampleRate,
                    channels = channels
                )
                out.write(frameBytes)
                posFrame += curBlock
                frameNumber++
                onProgress((posFrame.toFloat() / pcm.frameCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
            }
        }
        onProgress(1f)
    }

    private fun buildFlacVerbatimFrame(
        pcm: PcmAudioBuffer,
        startFrame: Int,
        blockFrames: Int,
        frameNumber: Long,
        sampleRate: Int,
        channels: Int
    ): ByteArray {
        val header = ArrayList<Byte>(16)
        // Sync code 0xFFF8 (fixed blocksize strategy)
        header.add(0xFF.toByte())
        header.add(0xF8.toByte())

        // Block size code: 0x0C = 4096, else 0x07 = 16-bit (blocksize-1) at end of header
        val blockCode = if (blockFrames == 4096) 0x0C else 0x07
        // Sample rate code
        val srCode = when (sampleRate) {
            88200 -> 0x01
            176400 -> 0x02
            192000 -> 0x03
            8000 -> 0x04
            16000 -> 0x05
            22050 -> 0x06
            24000 -> 0x07
            32000 -> 0x08
            44100 -> 0x09
            48000 -> 0x0A
            96000 -> 0x0B
            else -> 0x0D // 16-bit Hz at end of header
        }
        header.add(((blockCode shl 4) or srCode).toByte())

        // Channel assignment (0 = mono, 1 = left/right stereo) + sample size (4 = 16-bit) + reserved 0
        val chCode = if (channels == 1) 0 else 1
        header.add(((chCode shl 4) or (0x04 shl 1)).toByte())

        // UTF-8 coded frame number
        appendUtf8Number(header, frameNumber)

        if (blockCode == 0x07) {
            val bm1 = blockFrames - 1
            header.add(((bm1 shr 8) and 0xFF).toByte())
            header.add((bm1 and 0xFF).toByte())
        }
        if (srCode == 0x0D) {
            header.add(((sampleRate shr 8) and 0xFF).toByte())
            header.add((sampleRate and 0xFF).toByte())
        }

        val headerArr = ByteArray(header.size) { header[it] }
        val crc8 = computeFlacCrc8(headerArr)

        // Frame total size: header + crc8 (1) + per-channel (1 byte subframe header + blockFrames * 2) + crc16 (2)
        val bodySize = channels * (1 + blockFrames * 2)
        val total = ByteArray(headerArr.size + 1 + bodySize + 2)
        System.arraycopy(headerArr, 0, total, 0, headerArr.size)
        var cursor = headerArr.size
        total[cursor++] = crc8.toByte()

        // Subframes: 0x02 = Verbatim subframe (0 padding, type 000001, wasted=0)
        for (ch in 0 until channels) {
            total[cursor++] = 0x02
            for (f in 0 until blockFrames) {
                val sample = pcm.samples[(startFrame + f) * channels + ch].toInt()
                // Big-endian signed 16-bit PCM inside FLAC verbatim subframe
                total[cursor++] = ((sample shr 8) and 0xFF).toByte()
                total[cursor++] = (sample and 0xFF).toByte()
            }
        }

        val crc16 = computeFlacCrc16(total, cursor)
        total[cursor++] = ((crc16 shr 8) and 0xFF).toByte()
        total[cursor] = (crc16 and 0xFF).toByte()
        return total
    }

    private fun appendUtf8Number(out: MutableList<Byte>, value: Long) {
        when {
            value < 0x80L -> out.add(value.toByte())
            value < 0x800L -> {
                out.add((0xC0L or (value shr 6)).toByte())
                out.add((0x80L or (value and 0x3FL)).toByte())
            }
            value < 0x10000L -> {
                out.add((0xE0L or (value shr 12)).toByte())
                out.add((0x80L or ((value shr 6) and 0x3FL)).toByte())
                out.add((0x80L or (value and 0x3FL)).toByte())
            }
            else -> {
                out.add((0xF0L or (value shr 18)).toByte())
                out.add((0x80L or ((value shr 12) and 0x3FL)).toByte())
                out.add((0x80L or ((value shr 6) and 0x3FL)).toByte())
                out.add((0x80L or (value and 0x3FL)).toByte())
            }
        }
    }

    private fun computeFlacCrc8(data: ByteArray): Int {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF
            }
        }
        return crc
    }

    private fun computeFlacCrc16(data: ByteArray, length: Int): Int {
        var crc = 0
        for (i in 0 until length) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x8005) and 0xFFFF else (crc shl 1) and 0xFFFF
            }
        }
        return crc
    }

    private fun encodeM4a(
        pcm: PcmAudioBuffer,
        bitrateKbps: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val sampleRate = pcm.sampleRate.coerceIn(8000, 48000)
        val channels = pcm.channels.coerceIn(1, 2)
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        encodeWithMediaCodecAndMuxer(
            pcm = pcm,
            mimeType = MediaFormat.MIMETYPE_AUDIO_AAC,
            mediaFormat = format,
            muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
            outFile = outFile,
            onProgress = onProgress
        )
    }

    private fun encodeAacAdts(
        pcm: PcmAudioBuffer,
        bitrateKbps: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val sampleRate = pcm.sampleRate.coerceIn(8000, 48000)
        val channels = pcm.channels.coerceIn(1, 2)
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val rawBytes = shortsToLittleEndianBytes(pcm.samples)
        val freqIdx = sampleRateToAdtsIndex(sampleRate)

        BufferedOutputStream(FileOutputStream(outFile), 65536).use { out ->
            try {
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var offset = 0
                var inputDone = false
                var outputDone = false
                val bytesPerSec = sampleRate.toLong() * channels * 2L

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            inBuf.clear()
                            if (offset >= rawBytes.size) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val toCopy = min(inBuf.capacity(), rawBytes.size - offset)
                                inBuf.put(rawBytes, offset, toCopy)
                                val ptsUs = (offset.toLong() * 1_000_000L) / bytesPerSec
                                codec.queueInputBuffer(inIdx, 0, toCopy, ptsUs, 0)
                                offset += toCopy
                                onProgress((offset.toFloat() / rawBytes.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (!isConfig && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val packetLen = bufferInfo.size + 7
                            val adts = ByteArray(7)
                            fillAdtsHeader(adts, packetLen, freqIdx, channels)
                            out.write(adts)
                            val payload = ByteArray(bufferInfo.size)
                            outBuf.get(payload)
                            out.write(payload)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }
        }
        onProgress(1f)
    }

    private fun encodeOggOpus(
        pcm: PcmAudioBuffer,
        bitrateKbps: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val opusAttempt = runCatching {
                val resampled = AudioDspProcessor.normalizeFormat(pcm, 48000, pcm.channels.coerceIn(1, 2))
                val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, 48000, resampled.channels).apply {
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps.coerceIn(64, 320) * 1000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                encodeWithMediaCodecAndMuxer(
                    pcm = resampled,
                    mimeType = MediaFormat.MIMETYPE_AUDIO_OPUS,
                    mediaFormat = format,
                    muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG,
                    outFile = outFile,
                    onProgress = onProgress
                )
            }
            if (opusAttempt.isSuccess && outFile.exists() && outFile.length() > 0L) {
                return
            }
        }
        // Clean fallback for API < 29 or emulators lacking hardware Opus encoder
        encodeM4a(pcm, bitrateKbps, outFile, onProgress)
    }

    private fun encodeWithMediaCodecAndMuxer(
        pcm: PcmAudioBuffer,
        mimeType: String,
        mediaFormat: MediaFormat,
        muxerFormat: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val codec = MediaCodec.createEncoderByType(mimeType)
        val muxer = MediaMuxer(outFile.absolutePath, muxerFormat)
        var muxerStarted = false
        var trackIndex = -1
        val rawBytes = shortsToLittleEndianBytes(pcm.samples)
        val bytesPerSec = pcm.sampleRate.toLong() * pcm.channels * 2L

        try {
            codec.configure(mediaFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var offset = 0
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (offset >= rawBytes.size) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val toCopy = min(inBuf.capacity(), rawBytes.size - offset)
                            inBuf.put(rawBytes, offset, toCopy)
                            val ptsUs = (offset.toLong() * 1_000_000L) / bytesPerSec
                            codec.queueInputBuffer(inIdx, 0, toCopy, ptsUs, 0)
                            offset += toCopy
                            onProgress((offset.toFloat() / rawBytes.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (!isConfig && bufferInfo.size > 0 && muxerStarted) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
        onProgress(1f)
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun sampleRateToAdtsIndex(sampleRate: Int): Int = when (sampleRate) {
        96000 -> 0
        88200 -> 1
        64000 -> 2
        48000 -> 3
        44100 -> 4
        32000 -> 5
        24000 -> 6
        22050 -> 7
        16000 -> 8
        12000 -> 9
        11025 -> 10
        8000 -> 11
        else -> 4
    }

    private fun fillAdtsHeader(packet: ByteArray, packetLen: Int, freqIdx: Int, chanCfg: Int) {
        val profile = 2 // AAC LC
        packet[0] = 0xFF.toByte()
        packet[1] = 0xF9.toByte()
        packet[2] = (((profile - 1) shl 6) + (freqIdx shl 2) + (chanCfg shr 2)).toByte()
        packet[3] = (((chanCfg and 3) shl 6) + (packetLen shr 11)).toByte()
        packet[4] = ((packetLen and 0x7FF) shr 3).toByte()
        packet[5] = (((packetLen and 7) shl 5) + 0x1F).toByte()
        packet[6] = 0xFC.toByte()
    }
}
