package com.example.audio

import com.example.model.AudioEffectConfig
import com.example.model.MinusovkaConfig
import com.example.model.TrimConfig
import com.example.model.VocalRemovalMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

object AudioDspProcessor {

    private fun clampSample(value: Double): Short {
        val soft = if (abs(value) > 30000.0) {
            32760.0 * tanh(value / 32760.0)
        } else {
            value
        }
        return soft.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    /**
     * Ensures audio is 2-channel stereo at the requested sampleRate using linear interpolation.
     */
    fun normalizeFormat(input: PcmAudioBuffer, targetSampleRate: Int = input.sampleRate, targetChannels: Int = 2): PcmAudioBuffer {
        val srcFrames = input.frameCount
        if (srcFrames == 0) return input

        // First convert channel layout
        val stereoSamples: ShortArray = if (input.channels == targetChannels) {
            input.samples
        } else if (input.channels == 1 && targetChannels == 2) {
            ShortArray(srcFrames * 2).also { out ->
                for (f in 0 until srcFrames) {
                    val s = input.samples[f]
                    out[f * 2] = s
                    out[f * 2 + 1] = s
                }
            }
        } else {
            ShortArray(srcFrames).also { out ->
                for (f in 0 until srcFrames) {
                    val l = input.samples[f * input.channels].toInt()
                    val r = input.samples[f * input.channels + 1].toInt()
                    out[f] = ((l + r) / 2).toShort()
                }
            }
        }

        if (input.sampleRate == targetSampleRate) {
            return PcmAudioBuffer(stereoSamples, targetSampleRate, targetChannels)
        }

        val ratio = input.sampleRate.toDouble() / targetSampleRate.toDouble()
        val outFrames = max(1, (srcFrames / ratio).toInt())
        val out = ShortArray(outFrames * targetChannels)
        for (f in 0 until outFrames) {
            val srcPos = f * ratio
            val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, srcFrames - 1)
            val frac = srcPos - idx0
            for (ch in 0 until targetChannels) {
                val s0 = stereoSamples[idx0 * targetChannels + ch].toDouble()
                val s1 = stereoSamples[idx1 * targetChannels + ch].toDouble()
                out[f * targetChannels + ch] = clampSample(s0 + (s1 - s0) * frac)
            }
        }
        return PcmAudioBuffer(out, targetSampleRate, targetChannels)
    }

    /**
     * Precise millisecond trimming with raised-cosine Fade In and Fade Out.
     */
    fun trim(input: PcmAudioBuffer, config: TrimConfig): PcmAudioBuffer {
        val totalFrames = input.frameCount
        if (totalFrames == 0) return input
        val sr = input.sampleRate
        val ch = input.channels

        val startFrame = ((config.startMs * sr) / 1000L).toInt().coerceIn(0, max(0, totalFrames - 1))
        val endFrame = ((config.endMs * sr) / 1000L).toInt().coerceIn(startFrame + 1, totalFrames)
        val outFrames = endFrame - startFrame
        val out = ShortArray(outFrames * ch)
        System.arraycopy(input.samples, startFrame * ch, out, 0, outFrames * ch)

        val maxFadeFrames = outFrames / 2
        val requestedFadeFrames = ((config.fadeDurationMs * sr) / 1000L).toInt().coerceIn(0, maxFadeFrames)

        if (config.fadeInEnabled && requestedFadeFrames > 0) {
            for (f in 0 until requestedFadeFrames) {
                val gain = 0.5 * (1.0 - cos(PI * f.toDouble() / requestedFadeFrames.toDouble()))
                for (c in 0 until ch) {
                    val idx = f * ch + c
                    out[idx] = clampSample(out[idx] * gain)
                }
            }
        }

        if (config.fadeOutEnabled && requestedFadeFrames > 0) {
            val fadeStart = outFrames - requestedFadeFrames
            for (f in 0 until requestedFadeFrames) {
                val gain = 0.5 * (1.0 + cos(PI * f.toDouble() / requestedFadeFrames.toDouble()))
                val frameIdx = fadeStart + f
                for (c in 0 until ch) {
                    val idx = frameIdx * ch + c
                    out[idx] = clampSample(out[idx] * gain)
                }
            }
        }

        return PcmAudioBuffer(out, sr, ch)
    }

    /**
     * Applies Speed, Pitch shift (semitones), Echo delay line, and Volume Gain (dB).
     */
    fun applyEffects(
        input: PcmAudioBuffer,
        config: AudioEffectConfig,
        onProgress: (Float) -> Unit = {}
    ): PcmAudioBuffer {
        var working = input
        onProgress(0.15f)

        // 1. Pitch & Speed processing
        val pitchFactor = 2.0.pow(config.pitchSemitones.toDouble() / 12.0)
        val speedFactor = config.speedRatio.toDouble().coerceIn(0.5, 2.0)

        // Combined time-stretch factor so pitch and speed work independently:
        // Resample by pitchFactor (changes both pitch and speed by pitchFactor),
        // then time-stretch by (pitchFactor / speedFactor) using overlap-add to hit exact speed!
        val needsResample = abs(pitchFactor - 1.0) > 0.005 || abs(speedFactor - 1.0) > 0.005
        if (needsResample) {
            if (abs(pitchFactor - speedFactor) < 0.01) {
                // Pure varispeed resample (ultra-clean for Nightcore / Slowed)
                working = resampleByRate(working, speedFactor)
            } else {
                // Independent speed & pitch via OLA time-stretch + pitch resample
                val resampled = if (abs(pitchFactor - 1.0) > 0.005) {
                    resampleByRate(working, pitchFactor)
                } else {
                    working
                }
                val stretchRatio = pitchFactor / speedFactor
                working = if (abs(stretchRatio - 1.0) > 0.01) {
                    timeStretchOla(resampled, stretchRatio)
                } else {
                    resampled
                }
            }
        }
        onProgress(0.55f)

        // 2. Echo effect (feedback delay line)
        if (config.echoEnabled) {
            working = applyEcho(working, config.echoDelayMs, config.echoDecay)
        }
        onProgress(0.80f)

        // 3. Volume gain in dB with soft-clipping studio limiter
        if (abs(config.gainDb) > 0.1f) {
            val linearGain = 10.0.pow(config.gainDb.toDouble() / 20.0)
            val samples = working.samples.copyOf()
            for (i in samples.indices) {
                samples[i] = clampSample(samples[i] * linearGain)
            }
            working = working.copy(samples = samples)
        }
        onProgress(1.0f)
        return working
    }

    private fun resampleByRate(input: PcmAudioBuffer, rateFactor: Double): PcmAudioBuffer {
        val srcFrames = input.frameCount
        val ch = input.channels
        val outFrames = max(1, (srcFrames / rateFactor).toInt())
        val out = ShortArray(outFrames * ch)
        for (f in 0 until outFrames) {
            val pos = f * rateFactor
            val i0 = pos.toInt().coerceIn(0, srcFrames - 1)
            val i1 = (i0 + 1).coerceIn(0, srcFrames - 1)
            val frac = pos - i0
            for (c in 0 until ch) {
                val s0 = input.samples[i0 * ch + c].toDouble()
                val s1 = input.samples[i1 * ch + c].toDouble()
                out[f * ch + c] = clampSample(s0 + (s1 - s0) * frac)
            }
        }
        return PcmAudioBuffer(out, input.sampleRate, ch)
    }

    /**
     * Hann-windowed Overlap-Add (OLA) time-stretcher (ratio > 1 slows down / lengthens audio, ratio < 1 speeds up).
     */
    private fun timeStretchOla(input: PcmAudioBuffer, stretchRatio: Double): PcmAudioBuffer {
        val srcFrames = input.frameCount
        val ch = input.channels
        val sr = input.sampleRate
        val winSize = (sr * 0.04).toInt().coerceIn(512, 2048) // ~40ms window
        val synHop = winSize / 2
        val anaHop = max(1, (synHop / stretchRatio).roundToInt())

        val outFrames = max(winSize, (srcFrames * stretchRatio).toInt())
        val accum = DoubleArray(outFrames * ch)
        val norm = DoubleArray(outFrames)
        val window = DoubleArray(winSize) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1))) }

        var inPos = 0
        var outPos = 0
        while (inPos + winSize < srcFrames && outPos + winSize < outFrames) {
            for (i in 0 until winSize) {
                val w = window[i]
                norm[outPos + i] += w
                for (c in 0 until ch) {
                    accum[(outPos + i) * ch + c] += input.samples[(inPos + i) * ch + c] * w
                }
            }
            inPos += anaHop
            outPos += synHop
        }

        val out = ShortArray(outFrames * ch)
        for (f in 0 until outFrames) {
            val n = if (norm[f] > 1e-6) norm[f] else 1.0
            for (c in 0 until ch) {
                out[f * ch + c] = clampSample(accum[f * ch + c] / n)
            }
        }
        return PcmAudioBuffer(out, sr, ch)
    }

    private fun applyEcho(input: PcmAudioBuffer, delayMs: Int, decay: Float): PcmAudioBuffer {
        val sr = input.sampleRate
        val ch = input.channels
        val delayFrames = ((delayMs.coerceIn(60, 800) * sr) / 1000L).toInt()
        val tailFrames = min(sr * 2, delayFrames * 3)
        val totalOutFrames = input.frameCount + tailFrames
        val outDouble = DoubleArray(totalOutFrames * ch)

        for (i in input.samples.indices) {
            outDouble[i] = input.samples[i].toDouble()
        }

        val delaySamples = delayFrames * ch
        val safeDecay = decay.coerceIn(0.1f, 0.72f).toDouble()
        for (i in delaySamples until outDouble.size) {
            outDouble[i] += outDouble[i - delaySamples] * safeDecay
        }

        val out = ShortArray(outDouble.size)
        for (i in outDouble.indices) {
            out[i] = clampSample(outDouble[i])
        }
        return PcmAudioBuffer(out, sr, ch)
    }

    /**
     * Offline Minusovka (Vocal Remover) using multi-band Mid-Side phase cancellation:
     * - Low-pass (<160 Hz) preserves kick drum & bass guitar center energy
     * - Mid-band (160 Hz - 4200 Hz) cancels center-panned vocals (L - R)
     * - High-band (>4200 Hz) gently blends stereo air & cymbals
     */
    fun createMinusovka(
        input: PcmAudioBuffer,
        config: MinusovkaConfig,
        onProgress: (Float) -> Unit = {}
    ): PcmAudioBuffer {
        val stereo = if (input.channels == 2) input else normalizeFormat(input, input.sampleRate, 2)
        val frames = stereo.frameCount
        if (frames == 0) return stereo
        val sr = stereo.sampleRate.toDouble()
        val strength = config.strength.coerceIn(0.3f, 1.0f).toDouble()
        val bassGain = 10.0.pow(config.bassBoostDb.toDouble() / 20.0)

        // Single-pole filter coefficients
        val lpCut = 165.0 // Bass preservation cutoff
        val lpAlpha = (2.0 * PI * lpCut / sr).let { it / (it + 1.0) }

        val hpCut = 4200.0 // High air/cymbal cutoff
        val hpAlpha = 1.0 / (1.0 + 2.0 * PI * hpCut / sr)

        var lpMid = 0.0
        var hpPrevIn = 0.0
        var hpPrevOut = 0.0

        val out = ShortArray(frames * 2)
        val progressStep = max(1, frames / 20)

        for (f in 0 until frames) {
            if (f % progressStep == 0) {
                onProgress(f.toFloat() / frames.toFloat())
            }
            val l = stereo.samples[f * 2].toDouble()
            val r = stereo.samples[f * 2 + 1].toDouble()

            val mid = 0.5 * (l + r)
            val side = 0.5 * (l - r)

            // Low-pass filter on Mid channel (kick & bass)
            lpMid += lpAlpha * (mid - lpMid)

            // High-pass filter on Mid channel (hi-hats & sparkle)
            val hpMid = hpAlpha * (hpPrevOut + mid - hpPrevIn)
            hpPrevIn = mid
            hpPrevOut = hpMid

            // Vocal band is Mid minus Low and High
            val vocalMid = mid - lpMid - hpMid

            val (outL, outR) = when (config.mode) {
                VocalRemovalMode.STANDARD_KARAOKE -> {
                    val residualMid = mid * (1.0 - strength)
                    val boostedSide = side * (1.0 + 0.35 * strength)
                    Pair(residualMid + boostedSide, residualMid - boostedSide)
                }
                VocalRemovalMode.BASS_PRESERVE -> {
                    val preservedBass = lpMid * bassGain
                    val preservedHigh = hpMid * 0.45
                    val attenuatedVocal = vocalMid * (1.0 - strength)
                    val newMid = preservedBass + attenuatedVocal + preservedHigh
                    val boostedSide = side * (1.0 + 0.45 * strength)
                    Pair(newMid + boostedSide, newMid - boostedSide)
                }
                VocalRemovalMode.DEEP_MINUSOVKA -> {
                    val preservedBass = lpMid * (bassGain * 0.95)
                    val attenuatedVocal = vocalMid * (1.0 - min(0.99, strength * 1.05))
                    val preservedHigh = hpMid * 0.25
                    val newMid = preservedBass + attenuatedVocal + preservedHigh
                    val boostedSide = side * (1.0 + 0.60 * strength)
                    Pair(newMid + boostedSide, newMid - boostedSide)
                }
            }

            out[f * 2] = clampSample(outL)
            out[f * 2 + 1] = clampSample(outR)
        }

        onProgress(1.0f)
        return PcmAudioBuffer(out, stereo.sampleRate, 2)
    }

    /**
     * Merges multiple audio buffers sequentially into a single unified stereo 44.1kHz track,
     * with optional smooth 350ms crossfade transitions.
     */
    fun mergeTracks(
        tracks: List<PcmAudioBuffer>,
        smoothTransition: Boolean = true,
        targetSampleRate: Int = 44100
    ): PcmAudioBuffer {
        require(tracks.isNotEmpty()) { "At least one track is required" }
        val normalized = tracks.map { normalizeFormat(it, targetSampleRate, 2) }
        val crossfadeFrames = if (smoothTransition) (targetSampleRate * 0.35).toInt() else 0

        var totalFrames = 0
        normalized.forEachIndexed { idx, buf ->
            totalFrames += buf.frameCount
            if (idx > 0 && crossfadeFrames > 0) {
                val overlap = min(crossfadeFrames, min(buf.frameCount / 2, normalized[idx - 1].frameCount / 2))
                totalFrames -= overlap
            }
        }

        val out = ShortArray(max(1, totalFrames) * 2)
        var cursorFrame = 0

        normalized.forEachIndexed { idx, buf ->
            if (idx == 0 || crossfadeFrames == 0) {
                val framesToCopy = min(buf.frameCount, totalFrames - cursorFrame)
                System.arraycopy(buf.samples, 0, out, cursorFrame * 2, framesToCopy * 2)
                cursorFrame += framesToCopy
            } else {
                val prevFrames = normalized[idx - 1].frameCount
                val overlap = min(crossfadeFrames, min(buf.frameCount / 2, prevFrames / 2))
                val blendStart = max(0, cursorFrame - overlap)

                // Equal-power crossfade over overlap region
                for (f in 0 until overlap) {
                    val t = f.toDouble() / overlap.toDouble()
                    val fadeOutGain = cos(t * PI * 0.5)
                    val fadeInGain = sin(t * PI * 0.5)
                    val outIdx = (blendStart + f) * 2
                    val inIdx = f * 2
                    for (c in 0 until 2) {
                        val mixed = out[outIdx + c] * fadeOutGain + buf.samples[inIdx + c] * fadeInGain
                        out[outIdx + c] = clampSample(mixed)
                    }
                }

                // Copy remainder after overlap
                val remainingFrames = min(buf.frameCount - overlap, totalFrames - cursorFrame)
                if (remainingFrames > 0) {
                    System.arraycopy(
                        buf.samples,
                        overlap * 2,
                        out,
                        cursorFrame * 2,
                        remainingFrames * 2
                    )
                    cursorFrame += remainingFrames
                }
            }
        }

        return PcmAudioBuffer(out, targetSampleRate, 2)
    }
}
