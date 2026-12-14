package com.example

import com.example.audio.AudioDspProcessor
import com.example.audio.AudioEncoders
import com.example.audio.PcmAudioBuffer
import com.example.model.AudioEffectConfig
import com.example.model.MinusovkaConfig
import com.example.model.TrimConfig
import com.example.model.VocalRemovalMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioDspAndEncoderTest {

    private fun generateStereoTone(durationSec: Double, sampleRate: Int = 44100): PcmAudioBuffer {
        val frames = (durationSec * sampleRate).toInt()
        val samples = ShortArray(frames * 2)
        for (f in 0 until frames) {
            val t = f.toDouble() / sampleRate.toDouble()
            // Center vocal (440 Hz) + stereo side guitar (880 Hz opposite phase)
            val vocal = sin(2.0 * PI * 440.0 * t) * 12000.0
            val side = sin(2.0 * PI * 880.0 * t) * 6000.0
            samples[f * 2] = (vocal + side).toInt().toShort()
            samples[f * 2 + 1] = (vocal - side).toInt().toShort()
        }
        return PcmAudioBuffer(samples, sampleRate, 2)
    }

    @Test
    fun trimWithFadeProducesExactDuration() {
        val src = generateStereoTone(4.0)
        val trimmed = AudioDspProcessor.trim(
            src,
            TrimConfig(startMs = 1000L, endMs = 3000L, fadeInEnabled = true, fadeOutEnabled = true, fadeDurationMs = 500L)
        )
        assertEquals(2000L, trimmed.durationMs)
        // First sample should be faded near zero
        assertTrue(abs(trimmed.samples[0].toInt()) < 50)
    }

    @Test
    fun minusovkaSuppressesCenterVocalWhileKeepingStereoSide() {
        val src = generateStereoTone(1.0)
        val minus = AudioDspProcessor.createMinusovka(
            src,
            MinusovkaConfig(mode = VocalRemovalMode.STANDARD_KARAOKE, strength = 1.0f)
        )
        assertEquals(src.frameCount, minus.frameCount)
        // Side channel energy must remain strong
        val peak = minus.samples.maxOf { abs(it.toInt()) }
        assertTrue("Expected audible instrumental side signal, got peak=$peak", peak > 3000)
    }

    private fun toneAmplitude(buf: PcmAudioBuffer, freq: Double): Double {
        var re = 0.0
        var im = 0.0
        for (f in 0 until buf.frameCount) {
            val t = f.toDouble() / buf.sampleRate
            val x = buf.samples[f * 2].toDouble()
            re += x * sin(2.0 * PI * freq * t)
            im += x * kotlin.math.cos(2.0 * PI * freq * t)
        }
        return 2.0 * kotlin.math.sqrt(re * re + im * im) / buf.frameCount
    }

    @Test
    fun minusovkaRemovesCenterVocalCompletely() {
        val src = generateStereoTone(1.0)
        for (mode in VocalRemovalMode.entries) {
            val minus = AudioDspProcessor.createMinusovka(src, MinusovkaConfig(mode = mode, strength = 1.0f))
            val vocal = toneAmplitude(minus, 440.0)
            val guitar = toneAmplitude(minus, 880.0)
            assertTrue("$mode: vocal=$vocal guitar=$guitar", vocal < guitar * 0.02)
        }
    }

    @Test
    fun effectsAndMergeRunCleanly() {
        val a = generateStereoTone(0.5)
        val b = generateStereoTone(0.5)
        val fx = AudioDspProcessor.applyEffects(
            a,
            AudioEffectConfig(echoEnabled = true, speedRatio = 1.2f, pitchSemitones = 2f, gainDb = 3f)
        )
        assertTrue(fx.samples.isNotEmpty())
        val merged = AudioDspProcessor.mergeTracks(listOf(a, b), smoothTransition = true)
        assertTrue(merged.durationMs in 600L..1000L)
    }

    @Test
    fun wavEncoderProducesValidRiffHeader() {
        val src = generateStereoTone(0.25)
        val tmp = File.createTempFile("test_out", ".wav")
        try {
            AudioEncoders.encodeWav(src, tmp)
            val bytes = tmp.readBytes()
            assertEquals("RIFF", String(bytes.copyOfRange(0, 4), Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes.copyOfRange(8, 12), Charsets.US_ASCII))
            assertEquals(44 + src.samples.size * 2, bytes.size)
        } finally {
            tmp.delete()
        }
    }
}
