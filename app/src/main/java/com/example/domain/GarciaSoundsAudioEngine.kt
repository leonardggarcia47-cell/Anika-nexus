package com.example.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

enum class AudioTargetSampleRate(val hz: Int, val label: String) {
    RATE_44100(44_100, "44.1 kHz (CD Master)"),
    RATE_48000(48_000, "48 kHz (Studio / Video)")
}

enum class AudioTargetChannels(val channels: Int, val label: String) {
    STEREO(2, "Stereo (2 ch)"),
    MONO(1, "Mono (1 ch)")
}

data class AudioExportConfig(
    val targetSampleRate: AudioTargetSampleRate = AudioTargetSampleRate.RATE_44100,
    val targetChannels: AudioTargetChannels = AudioTargetChannels.STEREO,
    val bitsPerSample: Int = 16
)

data class AudioFileMetadata(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val bitrateBps: Long?,
    val sourceSampleRateHz: Int,
    val sourceChannels: Int,
    val fileSizeBytes: Long
)

data class AudioConversionResult(
    val outputFileName: String,
    val absolutePath: String,
    val sampleRateHz: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val durationMs: Long,
    val pcmFrameCount: Long,
    val fileSizeBytes: Long,
    val sha256Hex: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure-Kotlin Garcia Sounds DSP & RIFF/WAVE 16-bit PCM Audio Engine.
 * Handles WAV header serialization, stereo/mono channel conversion,
 * linear PCM sample rate conversion (44.1 kHz <-> 48 kHz), and metadata formatting.
 */
object GarciaSoundsAudioEngine {

    const val WAV_HEADER_SIZE_BYTES = 44
    const val SUPPORTED_BITS_PER_SAMPLE = 16

    fun validateExportConfig(sampleRateHz: Int, channels: Int): Result<Unit> = runCatching {
        require(sampleRateHz == 44_100 || sampleRateHz == 48_000) {
            "Unsupported WAV sample rate $sampleRateHz Hz. Select 44100 Hz or 48000 Hz."
        }
        require(channels == 1 || channels == 2) {
            "Unsupported channel count $channels. Select Mono (1) or Stereo (2)."
        }
    }

    /**
     * Builds a canonical 44-byte RIFF/WAVE PCM header (little-endian).
     */
    fun buildWavHeader(
        pcmDataSizeBytes: Int,
        sampleRateHz: Int,
        channels: Int,
        bitsPerSample: Int = SUPPORTED_BITS_PER_SAMPLE
    ): ByteArray {
        require(pcmDataSizeBytes >= 0) { "PCM data size cannot be negative" }
        validateExportConfig(sampleRateHz, channels).getOrThrow()
        require(bitsPerSample == 16) { "Only 16-bit PCM WAV encoding is supported" }

        val byteRate = sampleRateHz * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val riffChunkSize = 36 + pcmDataSizeBytes

        val buffer = ByteBuffer.allocate(WAV_HEADER_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        // RIFF chunk descriptor
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(riffChunkSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        // fmt subchunk
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM fmt chunk size
        buffer.putShort(1.toShort()) // AudioFormat = 1 (PCM)
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRateHz)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign)
        buffer.putShort(bitsPerSample.toShort())
        // data subchunk
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(pcmDataSizeBytes)
        return buffer.array()
    }

    /**
     * Converts interleaved 16-bit PCM samples between channel counts (1 <-> 2+)
     * and sample rates (e.g. 44.1 kHz <-> 48 kHz) using linear interpolation.
     */
    fun convertPcm16(
        samples: ShortArray,
        sourceSampleRate: Int,
        sourceChannels: Int,
        targetSampleRate: Int,
        targetChannels: Int
    ): ShortArray {
        if (samples.isEmpty()) return ShortArray(0)
        require(sourceSampleRate > 0) { "Source sample rate must be positive" }
        require(sourceChannels > 0) { "Source channels must be positive" }
        validateExportConfig(targetSampleRate, targetChannels).getOrThrow()

        val channelAdjusted = convertChannels(samples, sourceChannels, targetChannels)
        if (sourceSampleRate == targetSampleRate) {
            return channelAdjusted
        }
        return resampleLinear(channelAdjusted, targetChannels, sourceSampleRate, targetSampleRate)
    }

    fun convertChannels(
        samples: ShortArray,
        sourceChannels: Int,
        targetChannels: Int
    ): ShortArray {
        if (samples.isEmpty() || sourceChannels == targetChannels) return samples
        val frameCount = samples.size / sourceChannels
        if (frameCount == 0) return ShortArray(0)

        val out = ShortArray(frameCount * targetChannels)
        when {
            sourceChannels == 1 && targetChannels == 2 -> {
                for (i in 0 until frameCount) {
                    val s = samples[i]
                    out[i * 2] = s
                    out[i * 2 + 1] = s
                }
            }
            sourceChannels >= 2 && targetChannels == 1 -> {
                for (i in 0 until frameCount) {
                    var sum = 0
                    val base = i * sourceChannels
                    for (c in 0 until sourceChannels) {
                        sum += samples[base + c].toInt()
                    }
                    out[i] = (sum / sourceChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }
            else -> {
                for (i in 0 until frameCount) {
                    val srcBase = i * sourceChannels
                    val dstBase = i * targetChannels
                    for (c in 0 until targetChannels) {
                        out[dstBase + c] = if (c < sourceChannels) samples[srcBase + c] else samples[srcBase]
                    }
                }
            }
        }
        return out
    }

    fun resampleLinear(
        samples: ShortArray,
        channels: Int,
        sourceSampleRate: Int,
        targetSampleRate: Int
    ): ShortArray {
        if (samples.isEmpty() || sourceSampleRate == targetSampleRate) return samples
        val srcFrames = samples.size / channels
        if (srcFrames <= 1) return samples

        val ratio = sourceSampleRate.toDouble() / targetSampleRate.toDouble()
        val dstFrames = ((srcFrames.toDouble() * targetSampleRate.toDouble()) / sourceSampleRate.toDouble())
            .roundToInt()
            .coerceAtLeast(1)

        val out = ShortArray(dstFrames * channels)
        for (dstFrame in 0 until dstFrames) {
            val srcPos = dstFrame * ratio
            val idx0 = floor(srcPos).toInt().coerceIn(0, srcFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, srcFrames - 1)
            val frac = srcPos - idx0
            val dstBase = dstFrame * channels
            val base0 = idx0 * channels
            val base1 = idx1 * channels
            for (c in 0 until channels) {
                val s0 = samples[base0 + c].toDouble()
                val s1 = samples[base1 + c].toDouble()
                val interpolated = (s0 + (s1 - s0) * frac).roundToInt()
                out[dstBase + c] = interpolated.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    fun shortsToLittleEndianBytes(samples: ShortArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            buffer.putShort(sample)
        }
        return bytes
    }

    fun float32BytesToShortPcm16(byteBuffer: ByteBuffer, byteCount: Int): ShortArray {
        val floatCount = byteCount / 4
        val dup = byteBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val out = ShortArray(floatCount)
        for (i in 0 until floatCount) {
            val f = dup.float.coerceIn(-1.0f, 1.0f)
            out[i] = (f * 32767.0f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun littleEndianBytesToShortArray(byteBuffer: ByteBuffer, byteCount: Int): ShortArray {
        val sampleCount = byteCount / 2
        val dup = byteBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val out = ShortArray(sampleCount)
        for (i in 0 until sampleCount) {
            out[i] = dup.short
        }
        return out
    }

    fun sanitizeWavFileName(
        rawSourceName: String,
        sampleRateHz: Int,
        channels: Int
    ): String {
        val base = rawSourceName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .trim('_')
            .ifBlank { "garcia_sounds_master" }
            .take(48)
        val rateTag = if (sampleRateHz == 48_000) "48k" else "44k1"
        val chTag = if (channels == 1) "mono" else "stereo"
        return "${base}_${rateTag}_${chTag}.wav"
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "00:00"
        val totalSec = durationMs / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", min, sec)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return "0x" + digest.joinToString("") { "%02x".format(it) }
    }
}
